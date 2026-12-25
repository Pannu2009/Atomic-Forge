package com.arzh.atomicforge.client;
import com.arzh.atomicforge.block.AcceleratorComponentBlock;
import com.arzh.atomicforge.block.AcceleratorControllerBlock;
import com.arzh.atomicforge.blockentity.AcceleratorControllerBlockEntity;
import com.arzh.atomicforge.multiblock.AcceleratorLayout;
import com.arzh.atomicforge.multiblock.AcceleratorSize;
import com.arzh.atomicforge.multiblock.CoilPulse;
import com.arzh.atomicforge.multiblock.ComponentKind;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import java.util.HashMap;
import java.util.Map;

/**
 * Hologram reactor core in the chamber of a formed accelerator:
 * see-through shell with a bright rim, rotating wire globe, soft glowing
 * core, three fixed-tilt orbits with comet particles, a projector beam and
 * a progress ring, plus the particle swarm. Everything is sized from the chamber height, so nothing
 * cuts into the coils or the top frame.
 */
public class HologramRenderer
        implements BlockEntityRenderer<AcceleratorControllerBlockEntity> {

    public HologramRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override public boolean shouldRenderOffScreen(AcceleratorControllerBlockEntity be) { return true; }
    @Override public int getViewDistance() { return 128; }
    @Override public AABB getRenderBoundingBox(AcceleratorControllerBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(18);
    }

    /** Two blend modes, neither writes depth (that caused the hard-edged holes). */
    private static final class Types extends RenderType {
        private Types(String n, VertexFormat f, VertexFormat.Mode m, int size,
                      boolean crumbling, boolean sort, Runnable setup, Runnable clear) {
            super(n, f, m, size, crumbling, sort, setup, clear);
        }
        /** Normal translucency: still visible against a bright sky. */
        static final RenderType VEIL = make("atomicforge_holo_veil", TRANSLUCENT_TRANSPARENCY, true);
        /** Additive: the glow. */
        static final RenderType GLOW = make("atomicforge_holo_glow", LIGHTNING_TRANSPARENCY, false);

        private static RenderType make(String name, TransparencyStateShard blend, boolean sort) {
            return create(name, DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS,
                1536, false, sort, CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(blend)
                    .setWriteMaskState(COLOR_WRITE)
                    .setCullState(NO_CULL)
                    .createCompositeState(false));
        }
    }

    /** Per-frame drawing context. cam = camera position relative to the orb. */
    private record Ctx(Matrix4f m, Vector3f cam) {}

    /** Accumulated animation phase per controller. Phase only ever advances
     *  (speed eases between idle/running), so the loop never jumps or resets
     *  when a recipe starts/stops or game time wraps. */
    private static final class Anim {
        double phase; double lastTime = -1; float speed = 1f; float runBlend = 0f;
    }
    private final Map<BlockPos, Anim> anims = new HashMap<>();

    @Override public void render(AcceleratorControllerBlockEntity be, float partial,
            PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        int n = be.formedSize();
        if (n == 0 || be.getLevel() == null) return;
        if (!be.getBlockState().hasProperty(AcceleratorControllerBlock.FORMED)
                || !be.getBlockState().getValue(AcceleratorControllerBlock.FORMED)) return;

        Direction facing = be.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        double back = (n - 1) / 2.0;
        double cx = 0.5, cz = 0.5;
        switch (facing) {
            case SOUTH -> cz -= back;
            case NORTH -> cz += back;
            case EAST -> cx -= back;
            case WEST -> cx += back;
            default -> { }
        }
        // Half the open chamber height: 7x7 = 1.5, 11x11 = 2.5, 16x16 = 3.5.
        float half = n == 7 ? 1.5f : n == 11 ? 2.5f : 3.5f;

        boolean running = !be.activeRecipeId().isEmpty();
        Anim anim = anims.computeIfAbsent(be.getBlockPos(), k -> new Anim());
        double now = be.getLevel().getGameTime() + partial;
        double dt = anim.lastTime < 0 ? 0 : Math.max(0, Math.min(2.0, now - anim.lastTime));
        anim.lastTime = now;
        float targetSpeed = running ? 2.4f : 1.0f;
        anim.speed += (targetSpeed - anim.speed) * (float) Math.min(1.0, dt * 0.06);
        anim.runBlend += ((running ? 1f : 0f) - anim.runBlend) * (float) Math.min(1.0, dt * 0.08);
        anim.phase += dt * anim.speed;
        float time = (float) (anim.phase % (Math.PI * 2000));
        float bob = (float) Math.sin(time * 0.05f) * half * 0.03f;
        float pulse = 1f + (0.03f + 0.04f * anim.runBlend) * (float) Math.sin(time * 0.14f);
        float r = half * 0.55f * pulse;

        BlockPos pos = be.getBlockPos();
        Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Vector3f camLocal = new Vector3f(
            (float) (cam.x - (pos.getX() + cx)),
            (float) (cam.y - (pos.getY() + half + bob)),
            (float) (cam.z - (pos.getZ() + cz)));

        pose.pushPose();
        pose.translate(cx, half + bob, cz);
        Ctx c = new Ctx(pose.last().pose(), camLocal);

        // All VEIL geometry first, then all GLOW: never interleave the two buffers.
        VertexConsumer veil = buffers.getBuffer(Types.VEIL);
        beam(c, veil, half, bob, r, anim.runBlend, time);
        shell(c, veil, r, time);
        for (int i = 0; i < 3; i++) orbit(c, veil, i, half, time, 0.010f, 110);

        VertexConsumer glow = buffers.getBuffer(Types.GLOW);
        globe(c, glow, r * 1.02f, half * 0.006f, time);
        disc(c, glow, new Vector3f(), r * 0.85f, 30, 180, 230, (int) (70 + 40 * anim.runBlend));
        disc(c, glow, new Vector3f(), r * 0.48f, 110, 230, 255, (int) (130 + 60 * anim.runBlend));
        disc(c, glow, new Vector3f(), r * 0.22f, 255, 255, 255, 255);
        for (int i = 0; i < 3; i++) {
            orbit(c, glow, i, half, time, 0.022f, 45);
            comet(c, glow, i, half, time, running);
        }
        float halfWidth = n == 7 ? 2.5f : n == 11 ? 4.5f : 7f;
        particles(c, glow, AcceleratorParticles.update(be, be.getLevel().getGameTime(),
            running, halfWidth, half), partial, half, bob, running, anim.runBlend);
        if (running) progressRing(c, glow, half, bob, r, be.progressPercent() / 100f);
        coilPulse(be, glow, pose, n, facing, anim, cx, half + bob, cz);
        pose.popPose();
    }

    /** Sphere that is clear in the middle and bright at the rim, with a rising scan band. */
    private void shell(Ctx c, VertexConsumer vc, float r, float time) {
        int lat = 20, lon = 32;
        float scan = 0.5f + 0.5f * (float) Math.sin(time * 0.045f); // ping-pong, fades at poles, no loop reset
        for (int i = 0; i < lat; i++) {
            for (int j = 0; j < lon; j++) {
                shellVertex(c, vc, r, i, j, lat, lon, scan);
                shellVertex(c, vc, r, i + 1, j, lat, lon, scan);
                shellVertex(c, vc, r, i + 1, j + 1, lat, lon, scan);
                shellVertex(c, vc, r, i, j + 1, lat, lon, scan);
            }
        }
    }

    private void shellVertex(Ctx c, VertexConsumer vc, float r, int i, int j,
            int lat, int lon, float scan) {
        Vector3f normal = spherePoint(1f, (float) Math.PI * i / lat, (float) (Math.PI * 2) * j / lon);
        Vector3f p = new Vector3f(normal).mul(r);
        Vector3f view = new Vector3f(c.cam).sub(p).normalize();
        float rim = 1f - Math.abs(normal.dot(view));
        float height = (normal.y + 1f) * 0.5f;
        float band = Math.max(0f, 1f - Math.abs(height - scan) * 9f);
        int alpha = Math.min(200, (int) (10 + 150 * rim * rim * rim + 70 * band));
        vertex(c, vc, p, (int) (20 + 120 * band), (int) (170 + 70 * band), 235, alpha);
    }

    /** Slowly turning latitude and longitude lines. */
    private void globe(Ctx c, VertexConsumer vc, float r, float width, float time) {
        float turn = time * 0.012f;
        int seg = 40;
        for (int k = 0; k < 6; k++) {
            float phi = turn + (float) Math.PI * k / 6;
            for (int i = 0; i < seg; i++) {
                float t0 = (float) (Math.PI * 2) * i / seg, t1 = (float) (Math.PI * 2) * (i + 1) / seg;
                line(c, vc, spherePoint(r, t0, phi), spherePoint(r, t1, phi), width, 40, 190, 230, 60, 60);
            }
        }
        for (int k = 1; k < 4; k++) {
            float theta = (float) Math.PI * k / 4;
            for (int i = 0; i < seg; i++) {
                float p0 = (float) (Math.PI * 2) * i / seg, p1 = (float) (Math.PI * 2) * (i + 1) / seg;
                line(c, vc, spherePoint(r, theta, p0), spherePoint(r, theta, p1), width, 40, 190, 230, 60, 60);
            }
        }
    }

    /** Point on orbit i. Tilts stay shallow enough to clear floor and ceiling. */
    private Vector3f orbitPoint(int i, float half, float time, float angle) {
        float radius = half * 1.3f;
        float tilt = (float) Math.toRadians(i == 0 ? 8 : i == 1 ? 34 : -34);
        float yaw = (float) Math.toRadians(i * 60) + time * 0.004f;
        Vector3f p = new Vector3f((float) Math.cos(angle) * radius, 0f, (float) Math.sin(angle) * radius);
        return p.rotate(new Quaternionf().rotationY(yaw).rotateX(tilt));
    }

    private void orbit(Ctx c, VertexConsumer vc, int i, float half, float time,
            float widthFactor, int alpha) {
        int seg = 72;
        for (int s = 0; s < seg; s++) {
            float a0 = (float) (Math.PI * 2) * s / seg, a1 = (float) (Math.PI * 2) * (s + 1) / seg;
            line(c, vc, orbitPoint(i, half, time, a0), orbitPoint(i, half, time, a1),
                half * widthFactor, 30, 200, 235, alpha, alpha);
        }
    }

    /** A bright particle with a tapering, fading tail. */
    private void comet(Ctx c, VertexConsumer vc, int i, float half, float time, boolean running) {
        boolean warm = running && i == 1;
        int red = warm ? 190 : 130, green = warm ? 120 : 235, blue = 255;
        float head = time * (0.055f + i * 0.012f) + i * 2.1f;
        int seg = 24;
        float tail = 1.9f;
        for (int s = 0; s < seg; s++) {
            float f0 = (float) s / seg, f1 = (float) (s + 1) / seg;
            line(c, vc, orbitPoint(i, half, time, head - tail * f0), orbitPoint(i, half, time, head - tail * f1),
                half * 0.035f * (1f - f0), red, green, blue,
                (int) (230 * (1f - f0)), (int) (230 * (1f - f1)));
        }
        Vector3f p = orbitPoint(i, half, time, head);
        disc(c, vc, p, half * 0.11f, red, green, blue, 220);
        disc(c, vc, p, half * 0.045f, 255, 255, 255, 255);
    }

    /** The orbiting swarm, drawn as short streaks with a bright head. */
    private void particles(Ctx c, VertexConsumer vc, AcceleratorParticles.Swarm swarm,
            float partial, float half, float bob, boolean running, float runBlend) {
        float visible = 24f + 72f * runBlend; // swarm fades in/out, no count pop
        float width = 0.012f + half * 0.008f;
        for (int i = 0; i < swarm.count; i++) {
            float fade = Math.min(1f, Math.max(0f, (visible - i) / 6f));
            if (fade <= 0f) continue;
            float[] a = swarm.prev[i], b = swarm.pos[i];
            float dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2];
            // The pose is centred on the bobbing orb; the swarm is not.
            Vector3f head = new Vector3f(a[0] + dx * partial, a[1] + dy * partial - bob,
                a[2] + dz * partial);
            Vector3f tail = new Vector3f(head).sub(new Vector3f(dx, dy, dz).mul(2.5f));
            boolean warm = running && i % 4 == 0;
            int red = warm ? 200 : 150, green = warm ? 140 : 240, blue = 255;
            line(c, vc, tail, head, width, red, green, blue, 0, (int) (220 * fade));
            disc(c, vc, head, width * 2.2f, red, green, blue, (int) (230 * fade));
        }
    }

    /** Light cone rising from the floor into the orb; brightens and throws
     *  rising charge rings plus a roof beam while a recipe runs. */
    private void beam(Ctx c, VertexConsumer vc, float half, float bob, float r,
            float runBlend, float time) {
        int seg = 32;
        float floor = -half - bob + 0.02f, top = -r * 0.8f;
        int beamAlpha = (int) (55 + 90 * runBlend);
        for (int i = 0; i < seg; i++) {
            float a0 = (float) (Math.PI * 2) * i / seg, a1 = (float) (Math.PI * 2) * (i + 1) / seg;
            float x0 = (float) Math.cos(a0), z0 = (float) Math.sin(a0);
            float x1 = (float) Math.cos(a1), z1 = (float) Math.sin(a1);
            vertex(c, vc, new Vector3f(x0 * r * 0.25f, floor, z0 * r * 0.25f), 60, 220, 245, beamAlpha);
            vertex(c, vc, new Vector3f(x1 * r * 0.25f, floor, z1 * r * 0.25f), 60, 220, 245, beamAlpha);
            vertex(c, vc, new Vector3f(x1 * r * 0.65f, top, z1 * r * 0.65f), 60, 220, 245, 0);
            vertex(c, vc, new Vector3f(x0 * r * 0.65f, top, z0 * r * 0.65f), 60, 220, 245, 0);
        }
        // Rising charge rings: fade in at floor, out at orb (smooth loop).
        for (int k = 0; k < 3; k++) {
            float f = (float) ((time * 0.02 + k / 3.0) % 1.0);
            float y = floor + (top - floor) * f;
            float rad = r * (0.28f + 0.34f * f);
            int alpha = (int) ((40 + 130 * runBlend) * Math.sin(Math.PI * f));
            if (alpha <= 2) continue;
            for (int i = 0; i < seg; i++) {
                float a0 = (float) (Math.PI * 2) * i / seg, a1 = (float) (Math.PI * 2) * (i + 1) / seg;
                line(c, vc,
                    new Vector3f((float) Math.cos(a0) * rad, y, (float) Math.sin(a0) * rad),
                    new Vector3f((float) Math.cos(a1) * rad, y, (float) Math.sin(a1) * rad),
                    half * 0.012f, 120, 235, 255, alpha, alpha);
            }
        }
        // Thin beam from orb to roof while running.
        if (runBlend > 0.02f) {
            float roof = half - bob - 0.02f;
            int alpha = (int) (110 * runBlend);
            for (int i = 0; i < seg; i++) {
                float a0 = (float) (Math.PI * 2) * i / seg, a1 = (float) (Math.PI * 2) * (i + 1) / seg;
                float x0 = (float) Math.cos(a0), z0 = (float) Math.sin(a0);
                float x1 = (float) Math.cos(a1), z1 = (float) Math.sin(a1);
                vertex(c, vc, new Vector3f(x0 * r * 0.16f, r * 0.7f, z0 * r * 0.16f), 140, 240, 255, alpha);
                vertex(c, vc, new Vector3f(x1 * r * 0.16f, r * 0.7f, z1 * r * 0.16f), 140, 240, 255, alpha);
                vertex(c, vc, new Vector3f(x1 * r * 0.30f, roof, z1 * r * 0.30f), 140, 240, 255, 0);
                vertex(c, vc, new Vector3f(x0 * r * 0.30f, roof, z0 * r * 0.30f), 140, 240, 255, 0);
            }
        }
    }

    /** Cyan arc under the orb that fills as the recipe progresses. */
    private void progressRing(Ctx c, VertexConsumer vc, float half, float bob, float r, float progress) {
        int seg = 64;
        float y = -half * 0.82f - bob, radius = r * 1.15f;
        for (int i = 0; i < seg; i++) {
            float a0 = (float) (Math.PI * 2) * i / seg, a1 = (float) (Math.PI * 2) * (i + 1) / seg;
            boolean done = (i + 0.5f) / seg <= progress;
            line(c, vc,
                new Vector3f((float) Math.cos(a0) * radius, y, (float) Math.sin(a0) * radius),
                new Vector3f((float) Math.cos(a1) * radius, y, (float) Math.sin(a1) * radius),
                half * (done ? 0.03f : 0.008f), done ? 190 : 60, done ? 245 : 170, 255,
                done ? 230 : 60, done ? 230 : 60);
        }
    }

    /** Ribbon from a to b that always turns its face to the camera. */
    private void line(Ctx c, VertexConsumer vc, Vector3f a, Vector3f b, float width,
            int red, int green, int blue, int alphaA, int alphaB) {
        Vector3f dir = new Vector3f(b).sub(a);
        Vector3f side = dir.cross(new Vector3f(c.cam).sub(a));
        if (side.lengthSquared() < 1.0e-8f) return;
        side.normalize(width);
        vertex(c, vc, new Vector3f(a).add(side), red, green, blue, alphaA);
        vertex(c, vc, new Vector3f(a).sub(side), red, green, blue, alphaA);
        vertex(c, vc, new Vector3f(b).sub(side), red, green, blue, alphaB);
        vertex(c, vc, new Vector3f(b).add(side), red, green, blue, alphaB);
    }

    /** Soft round glow facing the camera: solid centre, transparent edge. */
    private void disc(Ctx c, VertexConsumer vc, Vector3f centre, float radius,
            int red, int green, int blue, int alpha) {
        Vector3f view = new Vector3f(c.cam).sub(centre).normalize();
        Vector3f ref = Math.abs(view.y) > 0.99f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
        Vector3f u = new Vector3f(ref).cross(view).normalize(radius);
        Vector3f v = new Vector3f(view).cross(u);
        int seg = 24;
        for (int i = 0; i < seg; i++) {
            float a0 = (float) (Math.PI * 2) * i / seg, a1 = (float) (Math.PI * 2) * (i + 1) / seg;
            Vector3f e0 = new Vector3f(centre).add(new Vector3f(u).mul((float) Math.cos(a0)))
                .add(new Vector3f(v).mul((float) Math.sin(a0)));
            Vector3f e1 = new Vector3f(centre).add(new Vector3f(u).mul((float) Math.cos(a1)))
                .add(new Vector3f(v).mul((float) Math.sin(a1)));
            vertex(c, vc, centre, red, green, blue, alpha);
            vertex(c, vc, e0, red, green, blue, 0);
            vertex(c, vc, e1, red, green, blue, 0);
            vertex(c, vc, centre, red, green, blue, alpha);
        }
    }

    private static Vector3f spherePoint(float r, float theta, float phi) {
        return new Vector3f(
            (float) (r * Math.sin(theta) * Math.cos(phi)),
            (float) (r * Math.cos(theta)),
            (float) (r * Math.sin(theta) * Math.sin(phi)));
    }

    /**
     * Travelling pulse around the formed coil ring (see CoilPulse for the
     * phase math). Drawn from the controller because it is the one client
     * block entity that already knows formed size, facing and running
     * state; component block entities carry no client-synced ring geometry.
     * The overlay is an additive band over the existing formed coil
     * texture's cyan stripe - no new texture, and the base model/texture
     * (including its connected look) is untouched. Only formed COIL blocks
     * are drawn; frame corners, ports and the controller still consume
     * perimeter slots, so the pulse keeps uniform spacing as it passes
     * them. Idle: subtle and slow. Running: brighter, and anim.phase
     * already advances faster (eased, so no jump on start/stop).
     * The pose is currently centred on the orb; undo that translation so
     * vertices can be placed in controller-block-local coordinates.
     */
    private void coilPulse(AcceleratorControllerBlockEntity be, VertexConsumer vc,
            PoseStack pose, int n, Direction facing, Anim anim,
            double orbCx, double orbCy, double orbCz) {
        Level level = be.getLevel();
        AcceleratorSize tier = null;
        for (AcceleratorSize s : AcceleratorSize.values())
            if (s.size() == n) tier = s;
        if (level == null || tier == null) return;
        // Same facing codes as AcceleratorLayout.rotate / controller BE.
        int code = switch (facing) {
            case SOUTH -> 0; case NORTH -> 1; case EAST -> 2; case WEST -> 3;
            default -> 0;
        };
        int controllerX = controllerX(level, be.getBlockPos(), tier, code);
        int perimeter = CoilPulse.perimeter(n);
        double head = CoilPulse.headAt(anim.phase, perimeter);
        float maxAlpha = 70f + 120f * anim.runBlend;

        pose.pushPose();
        pose.translate(-orbCx, -orbCy, -orbCz);
        Matrix4f m = pose.last().pose();
        for (int layer = 1; layer <= tier.coilLayers(); layer++) {
            int oy = layer - tier.controllerLayer();
            for (int z = 0; z < n; z++) {
                for (int x = 0; x < n; x++) {
                    if (!CoilPulse.isPerimeter(n, x, z)) continue;
                    int[] o = AcceleratorLayout.rotate(code, x - controllerX, z - (n - 1));
                    BlockState st = level.getBlockState(
                        be.getBlockPos().offset(o[0], oy, o[1]));
                    if (!(st.getBlock() instanceof AcceleratorComponentBlock b)
                            || b.kind() != ComponentKind.COIL
                            || !st.getValue(AcceleratorComponentBlock.FORMED))
                        continue;
                    int index = CoilPulse.indexAt(n, x, z);
                    int[] tLocal = CoilPulse.travelDir(n, x, z);
                    int[] nLocal = CoilPulse.outwardDir(n, x, z);
                    int[] t = AcceleratorLayout.rotate(code, tLocal[0], tLocal[1]);
                    int[] nor = AcceleratorLayout.rotate(code, nLocal[0], nLocal[1]);
                    float cxp = o[0] + 0.5f, cyp = oy + 0.5f, czp = o[1] + 0.5f;
                    float eps = 0.51f; // just off the face: no z-fighting
                    // Outer and inner side faces, band across the cyan stripe.
                    pulseBand(vc, m, index, perimeter, head, maxAlpha,
                        cxp + nor[0] * eps, cyp, czp + nor[1] * eps,
                        t[0], 0, t[1], 0, 1, 0);
                    pulseBand(vc, m, index, perimeter, head, maxAlpha,
                        cxp - nor[0] * eps, cyp, czp - nor[1] * eps,
                        t[0], 0, t[1], 0, 1, 0);
                    // Top face of the top coil layer only (lower tops are
                    // covered by the coil above).
                    if (layer == tier.coilLayers())
                        pulseBand(vc, m, index, perimeter, head, maxAlpha,
                            cxp, cyp + eps, czp,
                            t[0], 0, t[1], nor[0], 0, nor[1]);
                }
            }
        }
        pose.popPose();
    }

    /** Controller x on the south edge. Only the 16x16 has two candidates;
     *  pick the one whose first coil layer actually holds formed
     *  components, so the ring is never offset by one block. */
    private int controllerX(Level level, BlockPos controller,
            AcceleratorSize tier, int code) {
        int[] offsets = tier.controllerOffsets();
        if (offsets.length == 1) return offsets[0];
        int n = tier.size(), best = offsets[0], bestCount = -1;
        for (int cx : offsets) {
            int count = 0;
            for (int z = 0; z < n; z++)
                for (int x = 0; x < n; x++) {
                    if (!CoilPulse.isPerimeter(n, x, z)) continue;
                    int[] o = AcceleratorLayout.rotate(code, x - cx, z - (n - 1));
                    BlockState st = level.getBlockState(controller.offset(o[0], 0, o[1]));
                    if (st.getBlock() instanceof AcceleratorComponentBlock
                            && st.getValue(AcceleratorComponentBlock.FORMED))
                        count++;
                }
            if (count > bestCount) { bestCount = count; best = cx; }
        }
        return best;
    }

    /**
     * One block face of the pulse: a soft band centred on the face,
     * subdivided along the direction of travel. Vertex alpha is evaluated
     * at the vertex's exact ring coordinate u = (index + t) / perimeter,
     * so the t=1 edge of this block and the t=0 edge of the next block
     * get identical alpha - the seam cannot show. Axis A is the travel
     * direction, axis B crosses the band (vertical on side faces, outward
     * on the top face); the band profile fades to 0 at B = +/-0.16,
     * matching the formed texture's cyan stripe (rows 24-39 of 64).
     */
    private void pulseBand(VertexConsumer vc, Matrix4f m, int index, int perimeter,
            double head, float maxAlpha,
            float ox, float oy, float oz,
            float ax, float ay, float az, float bx, float by, float bz) {
        int segments = 4;
        float[] bandAt = {-0.16f, 0f, 0.16f};
        float[] profile = {0f, 1f, 0f};
        for (int s = 0; s < segments; s++) {
            double t0 = (double) s / segments, t1 = (double) (s + 1) / segments;
            double b0 = CoilPulse.brightness(
                CoilPulse.coordinate(index, t0, perimeter), head, perimeter);
            double b1 = CoilPulse.brightness(
                CoilPulse.coordinate(index, t1, perimeter), head, perimeter);
            if (maxAlpha * Math.max(b0, b1) <= 1f) continue; // invisible tail
            for (int row = 0; row < 2; row++) {
                pulseVertex(vc, m, ox, oy, oz, ax, ay, az, bx, by, bz,
                    t0, bandAt[row], b0, profile[row], maxAlpha);
                pulseVertex(vc, m, ox, oy, oz, ax, ay, az, bx, by, bz,
                    t1, bandAt[row], b1, profile[row], maxAlpha);
                pulseVertex(vc, m, ox, oy, oz, ax, ay, az, bx, by, bz,
                    t1, bandAt[row + 1], b1, profile[row + 1], maxAlpha);
                pulseVertex(vc, m, ox, oy, oz, ax, ay, az, bx, by, bz,
                    t0, bandAt[row + 1], b0, profile[row + 1], maxAlpha);
            }
        }
    }

    private void pulseVertex(VertexConsumer vc, Matrix4f m,
            float ox, float oy, float oz,
            float ax, float ay, float az, float bx, float by, float bz,
            double t, float band, double brightness, float profile, float maxAlpha) {
        float along = (float) (t - 0.5);
        int alpha = Math.round(maxAlpha * (float) brightness * profile);
        // Dim cyan in the tail, near-white cyan at the head.
        int red = (int) (40 + 150 * brightness);
        int green = (int) (180 + 65 * brightness);
        vc.addVertex(m,
            ox + ax * along + bx * band,
            oy + ay * along + by * band,
            oz + az * along + bz * band)
            .setColor(red, green, 255, alpha);
    }

    private void vertex(Ctx c, VertexConsumer vc, Vector3f p, int red, int green, int blue, int alpha) {
        vc.addVertex(c.m, p.x, p.y, p.z).setColor(red, green, blue, alpha);
    }
}
