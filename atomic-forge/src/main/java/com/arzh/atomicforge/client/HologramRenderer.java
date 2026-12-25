package com.arzh.atomicforge.client;
import com.arzh.atomicforge.block.AcceleratorComponentBlock;
import com.arzh.atomicforge.block.AcceleratorControllerBlock;
import com.arzh.atomicforge.blockentity.AcceleratorControllerBlockEntity;
import com.arzh.atomicforge.machine.CoolingLogic;
import com.arzh.atomicforge.multiblock.AcceleratorLayout;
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
import net.minecraft.core.registries.BuiltInRegistries;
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
 *
 * <p>Storage/thermal read-out (1.0.6 lane C, client renderer only):
 * coolant level fills the orb from the bottom (blue cold water, brighter
 * cyan ice water) with a swirling surface and three spiral ribbons
 * climbing to the fill line; steam pressure drives white wisps rising
 * and spiralling off the orb plus an expanding pressure ring; machine
 * temperature shifts shell/core colour cyan -&gt; violet -&gt; hot red
 * (log scale, 100C = 0, 100,000C = 1) and core intensity. All levels
 * are eased per-controller blends over the synced tank/temperature
 * values, and every phase derives from the accumulated anim.phase, so
 * nothing pops or resets when tanks sync, recipes start/stop, or game
 * time wraps. Performance is capped by construction: the added effect
 * is at most ~700 fixed quads per controller per frame (fill 280 +
 * surface 80 + spirals 144 + wisps 160 + ring 48), independent of tank
 * amounts, and spirals/wisps are skipped beyond 64 blocks.
 */
public class HologramRenderer
        implements BlockEntityRenderer<AcceleratorControllerBlockEntity> {

    public HologramRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override public boolean shouldRenderOffScreen(AcceleratorControllerBlockEntity be) { return true; }
    @Override public int getViewDistance() { return 128; }
    @Override public AABB getRenderBoundingBox(AcceleratorControllerBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(Math.max(18, Math.max(be.formedSize(), be.formedHeight()) + 4));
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
        // Eased storage/thermal blends (0..1), snapped on first sight
        // so a freshly loaded machine does not fake-fill from empty.
        float coolantLevel = 0f; float steamLevel = 0f; float steamPressure = 0f;
        float heat = 0f; float iceBlend = 0f;
    }
    private final Map<BlockPos, Anim> anims = new HashMap<>();

    @Override public void render(AcceleratorControllerBlockEntity be, float partial,
            PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        int n = be.formedSize();
        if (n == 0 || be.getLevel() == null) return;
        if (!be.getBlockState().hasProperty(AcceleratorControllerBlock.FORMED)
                || !be.getBlockState().getValue(AcceleratorControllerBlock.FORMED)) return;

        Direction facing = be.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        int hgt = Math.max(5, be.formedHeight());
        // Chamber centre relative to the controller, free-size:
        // lateral centre minus controller offset, inward to centre,
        // vertical centre minus controller height offset.
        double lat = (n - 1) / 2.0 - be.controllerLeft();
        double back = (n - 1) / 2.0;
        double cx = 0.5, cz = 0.5;
        int code0 = switch (facing) {
            case SOUTH -> 0; case NORTH -> 1; case EAST -> 2; case WEST -> 3;
            default -> 0;
        };
        // Keep fractional centre for even widths.
        double[] centreExact = switch (code0) {
            case 0 -> new double[]{lat, -back};
            case 1 -> new double[]{-lat, back};
            case 2 -> new double[]{-back, -lat};
            default -> new double[]{back, lat};
        };
        cx += centreExact[0];
        cz += centreExact[1];
        double centreY = (hgt - 1) / 2.0 - be.controllerDown();
        // Orb fits the smaller of chamber width/height.
        float half = (float) Math.max(1.0,
            Math.min((n - 2) / 2.0, (hgt - 2) / 2.0));

        boolean running = !be.activeRecipeId().isEmpty();
        Anim anim = anims.computeIfAbsent(be.getBlockPos(), k -> new Anim());
        double now = be.getLevel().getGameTime() + partial;
        boolean firstSight = anim.lastTime < 0;
        double dt = firstSight ? 0 : Math.max(0, Math.min(2.0, now - anim.lastTime));
        anim.lastTime = now;
        float targetSpeed = running ? 2.4f : 1.0f;
        anim.speed += (targetSpeed - anim.speed) * (float) Math.min(1.0, dt * 0.06);
        anim.runBlend += ((running ? 1f : 0f) - anim.runBlend) * (float) Math.min(1.0, dt * 0.08);
        anim.phase += dt * anim.speed;
        // Storage/thermal targets from the synced client state, eased
        // so 10-tick sync steps and tank jumps never pop.
        float coolantTarget = be.coolantTank.getCapacity() <= 0 ? 0f
            : clamp01(be.coolantTank.getFluidAmount()
                / (float) be.coolantTank.getCapacity());
        String cid = be.coolantTank.getFluid().isEmpty() ? "" :
            BuiltInRegistries.FLUID.getKey(
                be.coolantTank.getFluid().getFluid()).toString();
        float iceTarget = CoolingLogic.kindOf(cid) == CoolingLogic.Kind.ICE
            ? 1f : 0f;
        // Steam read-out scaled by pressure (100 bar = full, the top
        // recipe pressure), sqrt so low pressure is still visible.
        float steamPressureTarget = clamp01(be.steamPressureBar() / 100.0);
        float steamTarget = (float) Math.sqrt(steamPressureTarget);
        double tempC = be.state.temperature.current();
        float heatTarget = tempC <= 100.0 ? 0f : clamp01(
            Math.log10(tempC / 100.0) / 3.0);
        if (firstSight) {
            anim.coolantLevel = coolantTarget;
            anim.steamLevel = steamTarget;
            anim.steamPressure = steamPressureTarget;
            anim.heat = heatTarget;
            anim.iceBlend = iceTarget;
        } else {
            anim.coolantLevel = ease(anim.coolantLevel, coolantTarget, dt, 0.04);
            anim.steamLevel = ease(anim.steamLevel, steamTarget, dt, 0.06);
            anim.steamPressure = ease(anim.steamPressure, steamPressureTarget, dt, 0.06);
            anim.heat = ease(anim.heat, heatTarget, dt, 0.05);
            anim.iceBlend = ease(anim.iceBlend, iceTarget, dt, 0.05);
        }
        float time = (float) (anim.phase % (Math.PI * 2000));
        float bob = (float) Math.sin(time * 0.05f) * half * 0.03f;
        float pulse = 1f + (0.03f + 0.04f * anim.runBlend) * (float) Math.sin(time * 0.14f);
        float r = half * 0.55f * pulse;

        BlockPos pos = be.getBlockPos();
        Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Vector3f camLocal = new Vector3f(
            (float) (cam.x - (pos.getX() + cx)),
            (float) (cam.y - (pos.getY() + centreY + 0.5 + bob)),
            (float) (cam.z - (pos.getZ() + cz)));

        pose.pushPose();
        pose.translate(cx, centreY + 0.5 + bob, cz);
        Ctx c = new Ctx(pose.last().pose(), camLocal);

        boolean detail = camLocal.lengthSquared() < 64f * 64f;
        int[] heatRgb = heatColour(anim.heat);
        // All VEIL geometry first, then all GLOW: never interleave the two buffers.
        VertexConsumer veil = buffers.getBuffer(Types.VEIL);
        chamberVolumes(c, veil, n, hgt, bob, anim.coolantLevel,
            anim.iceBlend, anim.steamPressure, anim.heat, time);
        beam(c, veil, half, bob, r, anim.runBlend, time);
        coolantFill(c, veil, r, anim.coolantLevel, anim.iceBlend, time);
        shell(c, veil, r, time, anim.heat);
        for (int i = 0; i < 3; i++) orbit(c, veil, i, half, time, 0.010f, 110);

        VertexConsumer glow = buffers.getBuffer(Types.GLOW);
        globe(c, glow, r * 1.02f, half * 0.006f, time);
        disc(c, glow, new Vector3f(), r * (0.85f + 0.15f * anim.heat),
            heatRgb[0], heatRgb[1], heatRgb[2],
            (int) (70 + 40 * anim.runBlend + 60 * anim.heat));
        disc(c, glow, new Vector3f(), r * 0.48f,
            lerp(110, heatRgb[0], anim.heat * 0.6f),
            lerp(230, heatRgb[1], anim.heat * 0.6f),
            lerp(255, heatRgb[2], anim.heat * 0.6f),
            (int) (130 + 60 * anim.runBlend + 40 * anim.heat));
        disc(c, glow, new Vector3f(), r * 0.22f, 255, 255, 255, 255);
        if (detail) coolantSpirals(c, glow, half, r,
            anim.coolantLevel, anim.iceBlend, time);
        steamRing(c, glow, half, r, anim.steamLevel, time);
        if (detail) steamWisps(c, glow, half, r,
            anim.steamLevel, anim.heat, time);
        for (int i = 0; i < 3; i++) {
            orbit(c, glow, i, half, time, 0.022f, 45);
            comet(c, glow, i, half, time, running);
        }
        float halfWidth = Math.max(1f, (n - 2) / 2f);
        particles(c, glow, AcceleratorParticles.update(be, be.getLevel().getGameTime(),
            running, halfWidth, half), partial, half, bob, running, anim.runBlend);
        if (running) progressRing(c, glow, half, bob, r, be.progressPercent() / 100f);
        coilPulse(be, glow, pose, n, facing, anim, cx, centreY + 0.5 + bob, cz);
        pose.popPose();
    }

    /** Sphere that is clear in the middle and bright at the rim, with a rising scan band.
     *  Heat shifts the rim colour toward violet/red and lifts alpha. */
    private void shell(Ctx c, VertexConsumer vc, float r, float time, float heat) {
        int lat = 20, lon = 32;
        float scan = 0.5f + 0.5f * (float) Math.sin(time * 0.045f); // ping-pong, fades at poles, no loop reset
        int[] heatRgb = heatColour(heat);
        for (int i = 0; i < lat; i++) {
            for (int j = 0; j < lon; j++) {
                shellVertex(c, vc, r, i, j, lat, lon, scan, heat, heatRgb);
                shellVertex(c, vc, r, i + 1, j, lat, lon, scan, heat, heatRgb);
                shellVertex(c, vc, r, i + 1, j + 1, lat, lon, scan, heat, heatRgb);
                shellVertex(c, vc, r, i, j + 1, lat, lon, scan, heat, heatRgb);
            }
        }
    }

    private void shellVertex(Ctx c, VertexConsumer vc, float r, int i, int j,
            int lat, int lon, float scan, float heat, int[] heatRgb) {
        Vector3f normal = spherePoint(1f, (float) Math.PI * i / lat, (float) (Math.PI * 2) * j / lon);
        Vector3f p = new Vector3f(normal).mul(r);
        Vector3f view = new Vector3f(c.cam).sub(p).normalize();
        float rim = 1f - Math.abs(normal.dot(view));
        float height = (normal.y + 1f) * 0.5f;
        float band = Math.max(0f, 1f - Math.abs(height - scan) * 9f);
        int alpha = Math.min(220, (int) (10 + 150 * rim * rim * rim + 70 * band
            + 40 * heat * rim));
        float mix = heat * 0.75f;
        vertex(c, vc, p,
            lerp((int) (20 + 120 * band), heatRgb[0], mix),
            lerp((int) (170 + 70 * band), heatRgb[1], mix),
            lerp(235, heatRgb[2], mix), alpha);
    }

    // ---- Storage / thermal effect (see class doc for caps) ----

    private static float clamp01(double v) {
        return (float) Math.max(0.0, Math.min(1.0, v));
    }
    private static float ease(float cur, float target, double dt, double rate) {
        return cur + (target - cur) * (float) Math.min(1.0, dt * rate);
    }
    private static int lerp(int a, int b, float t) {
        return Math.round(a + (b - a) * Math.max(0f, Math.min(1f, t)));
    }
    /** Cyan (cool) -> violet (hot) -> red (extreme), heat 0..1. */
    private static int[] heatColour(float heat) {
        if (heat < 0.5f) {
            float t = heat * 2f;
            return new int[]{lerp(30, 170, t), lerp(180, 140, t), lerp(230, 255, t)};
        }
        float t = (heat - 0.5f) * 2f;
        return new int[]{lerp(170, 255, t), lerp(140, 90, t), lerp(255, 80, t)};
    }
    /** Coolant colour: deep blue cold water -> bright cyan ice water. */
    private static int[] coolantColour(float iceBlend) {
        return new int[]{lerp(20, 90, iceBlend), lerp(110, 220, iceBlend),
            lerp(230, 255, iceBlend)};
    }

    /**
     * Coolant stored in the orb: translucent volume below the fill
     * line (level = tank fraction, mapped to height), a swirling
     * alpha pattern, and a brighter surface disc + rim at the fill
     * line. 10x28 fill quads + 32 surface + 48 rim, fixed.
     */
    private void coolantFill(Ctx c, VertexConsumer vc, float r,
            float level, float iceBlend, float time) {
        if (level < 0.01f) return;
        int[] rgb = coolantColour(iceBlend);
        float fillY = -r + 2f * r * level;
        int rows = 10, lon = 28;
        for (int row = 0; row < rows; row++) {
            float y0 = -r + 2f * r * row / rows;
            float y1 = Math.min(fillY, -r + 2f * r * (row + 1) / rows);
            if (y1 <= y0) break;
            float rad0 = (float) Math.sqrt(Math.max(0f, r * r - y0 * y0)) * 0.97f;
            float rad1 = (float) Math.sqrt(Math.max(0f, r * r - y1 * y1)) * 0.97f;
            for (int j = 0; j < lon; j++) {
                float a0 = (float) (Math.PI * 2) * j / lon;
                float a1 = (float) (Math.PI * 2) * (j + 1) / lon;
                // Swirl: three-lobed pattern rotating with phase.
                float swirl = 0.5f + 0.5f * (float) Math.sin(
                    a0 * 3f - time * 0.07f + y0 * 2.5f);
                int alpha = (int) ((22 + 44 * level) * (0.55f + 0.45f * swirl));
                vertex(c, vc, new Vector3f((float) Math.cos(a0) * rad0, y0,
                    (float) Math.sin(a0) * rad0), rgb[0], rgb[1], rgb[2], alpha);
                vertex(c, vc, new Vector3f((float) Math.cos(a1) * rad0, y0,
                    (float) Math.sin(a1) * rad0), rgb[0], rgb[1], rgb[2], alpha);
                vertex(c, vc, new Vector3f((float) Math.cos(a1) * rad1, y1,
                    (float) Math.sin(a1) * rad1), rgb[0], rgb[1], rgb[2], alpha);
                vertex(c, vc, new Vector3f((float) Math.cos(a0) * rad1, y1,
                    (float) Math.sin(a0) * rad1), rgb[0], rgb[1], rgb[2], alpha);
            }
        }
        // Surface: horizontal fan, bright centre, plus a rim ring.
        float surfRad = (float) Math.sqrt(Math.max(0f, r * r - fillY * fillY)) * 0.97f;
        if (surfRad < r * 0.05f) return;
        int seg = 32;
        int centreAlpha = (int) (50 + 70 * level);
        for (int j = 0; j < seg; j++) {
            float a0 = (float) (Math.PI * 2) * j / seg;
            float a1 = (float) (Math.PI * 2) * (j + 1) / seg;
            Vector3f e0 = new Vector3f((float) Math.cos(a0) * surfRad, fillY,
                (float) Math.sin(a0) * surfRad);
            Vector3f e1 = new Vector3f((float) Math.cos(a1) * surfRad, fillY,
                (float) Math.sin(a1) * surfRad);
            vertex(c, vc, new Vector3f(0, fillY, 0), rgb[0], rgb[1], rgb[2], centreAlpha);
            vertex(c, vc, e0, rgb[0], rgb[1], rgb[2], centreAlpha / 3);
            vertex(c, vc, e1, rgb[0], rgb[1], rgb[2], centreAlpha / 3);
            vertex(c, vc, new Vector3f(0, fillY, 0), rgb[0], rgb[1], rgb[2], centreAlpha);
        }
        for (int j = 0; j < 48; j++) {
            float a0 = (float) (Math.PI * 2) * j / 48;
            float a1 = (float) (Math.PI * 2) * (j + 1) / 48;
            int alpha = (int) (90 + 110 * level);
            line(c, vc,
                new Vector3f((float) Math.cos(a0) * surfRad, fillY,
                    (float) Math.sin(a0) * surfRad),
                new Vector3f((float) Math.cos(a1) * surfRad, fillY,
                    (float) Math.sin(a1) * surfRad),
                r * 0.02f, rgb[0], rgb[1], rgb[2], alpha, alpha);
        }
    }

    /** Three spiral ribbons winding up the outside of the shell to the
     *  coolant fill line; length and alpha scale with level. 3x48 quads. */
    private void coolantSpirals(Ctx c, VertexConsumer vc, float half, float r,
            float level, float iceBlend, float time) {
        if (level < 0.01f) return;
        int[] rgb = coolantColour(iceBlend);
        float fillY = -r + 2f * r * level;
        int seg = 48;
        for (int k = 0; k < 3; k++) {
            Vector3f prev = null;
            int prevAlpha = 0;
            for (int s = 0; s <= seg; s++) {
                float t = (float) s / seg;
                float y = -r * 0.85f + t * (fillY + r * 0.85f);
                float angle = t * (float) (Math.PI * 4) + k * (float) (Math.PI * 2 / 3)
                    - time * 0.06f;
                float rad = r * 1.07f * (float) Math.sqrt(
                    Math.max(0.15f, 1f - 0.55f * (y / r) * (y / r)));
                Vector3f p = new Vector3f((float) Math.cos(angle) * rad, y,
                    (float) Math.sin(angle) * rad);
                int alpha = (int) ((30 + 130 * level)
                    * Math.sqrt(Math.sin(Math.PI * t)));
                if (prev != null && (alpha > 2 || prevAlpha > 2))
                    line(c, vc, prev, p, half * 0.018f,
                        rgb[0], rgb[1], rgb[2], prevAlpha, alpha);
                prev = p;
                prevAlpha = alpha;
            }
        }
    }

    /** Equatorial pressure ring: radius, pulse and alpha grow with
     *  steam pressure. 48 quads. */
    private void steamRing(Ctx c, VertexConsumer vc, float half, float r,
            float steam, float time) {
        if (steam < 0.02f) return;
        float rad = r * (1.28f + 0.18f * steam)
            + (float) Math.sin(time * 0.1f) * r * 0.02f * steam;
        float y = (float) Math.sin(time * 0.03f) * r * 0.08f;
        int alpha = (int) (20 + 90 * steam);
        for (int j = 0; j < 48; j++) {
            float a0 = (float) (Math.PI * 2) * j / 48;
            float a1 = (float) (Math.PI * 2) * (j + 1) / 48;
            line(c, vc,
                new Vector3f((float) Math.cos(a0) * rad, y,
                    (float) Math.sin(a0) * rad),
                new Vector3f((float) Math.cos(a1) * rad, y,
                    (float) Math.sin(a1) * rad),
                half * 0.014f, 235, 245, 255, alpha, alpha);
        }
    }

    /**
     * White steam wisps rising and spiralling off the orb. Count,
     * size and alpha scale with steam pressure; heat tints them warm
     * and brightens them. Each wisp's lifecycle phase derives from
     * anim.phase with a sin fade in/out, so wraps are invisible.
     * At most 10 billboards x 16 segments.
     */
    private void steamWisps(Ctx c, VertexConsumer vc, float half, float r,
            float steam, float heat, float time) {
        if (steam < 0.02f) return;
        float visible = 2f + 8f * steam;
        for (int i = 0; i < 10; i++) {
            float fade = clamp01((visible - i) / 2f);
            if (fade <= 0f) continue;
            double cycle = time * 0.008 * (0.8 + 0.04 * i) + i * 0.618;
            float p = (float) (cycle - Math.floor(cycle));
            float life = (float) Math.sin(Math.PI * p);
            float angle = i * 2.4f + p * 2.2f + time * 0.01f;
            float rad = r * (0.55f + 0.75f * p);
            float y = Math.min(half * 0.9f, r * 0.35f + p * half * 0.95f);
            Vector3f pos = new Vector3f((float) Math.cos(angle) * rad, y,
                (float) Math.sin(angle) * rad);
            float size = half * (0.10f + 0.20f * p) * (0.7f + 0.5f * steam);
            int alpha = (int) ((26 + 74 * steam + 40 * heat) * life * fade);
            if (alpha <= 2) continue;
            disc(c, vc, pos, size, 255,
                lerp(245, 205, heat), lerp(255, 190, heat), alpha, 16);
        }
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
        disc(c, vc, centre, radius, red, green, blue, alpha, 24);
    }
    private void disc(Ctx c, VertexConsumer vc, Vector3f centre, float radius,
            int red, int green, int blue, int alpha, int seg) {
        Vector3f view = new Vector3f(c.cam).sub(centre).normalize();
        Vector3f ref = Math.abs(view.y) > 0.99f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
        Vector3f u = new Vector3f(ref).cross(view).normalize(radius);
        Vector3f v = new Vector3f(view).cross(u);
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
     * Travelling pulse around every horizontal perimeter layer of the
     * free-size shell (see CoilPulse for phase math: one block's end
     * alpha equals the next block's start, including wrap). Only
     * indices near the pulse head are visited, so a 64-wide, 32-high
     * shell costs the same per frame as a 7x7. Floor/roof interior
     * coils are not on a perimeter and do not pulse (documented).
     */
    private void coilPulse(AcceleratorControllerBlockEntity be, VertexConsumer vc,
            PoseStack pose, int n, Direction facing, Anim anim,
            double orbCx, double orbCy, double orbCz) {
        Level level = be.getLevel();
        if (level == null || n < 3) return;
        int hgt = Math.max(5, be.formedHeight());
        int code = switch (facing) {
            case SOUTH -> 0; case NORTH -> 1; case EAST -> 2; case WEST -> 3;
            default -> 0;
        };
        int perimeter = CoilPulse.perimeter(n);
        double head = CoilPulse.headAt(anim.phase, perimeter);
        float maxAlpha = 70f + 120f * anim.runBlend;
        int headIndex = (int) Math.floor(head * perimeter);
        int tail = 14; // brightness e^-14/2.5 is invisible
        pose.pushPose();
        pose.translate(-orbCx, -orbCy, -orbCz);
        Matrix4f m = pose.last().pose();
        for (int y = 0; y < hgt; y++) {
            int oy = y - be.controllerDown();
            for (int k = 0; k <= tail; k++) {
                int index = headIndex - k;
                int[] xz = CoilPulse.posAtIndex(n, index);
                int x = xz[0], z = xz[1];
                int[] o = AcceleratorLayout.rotate(code,
                    x - be.controllerLeft(), z - (n - 1));
                BlockState st = level.getBlockState(
                    be.getBlockPos().offset(o[0], oy, o[1]));
                if (!(st.getBlock() instanceof AcceleratorComponentBlock b)
                        || b.kind() != ComponentKind.COIL
                        || !st.getValue(AcceleratorComponentBlock.FORMED))
                    continue;
                int idx = CoilPulse.indexAt(n, x, z);
                int[] tLocal = CoilPulse.travelDir(n, x, z);
                int[] nLocal = CoilPulse.outwardDir(n, x, z);
                int[] t = AcceleratorLayout.rotate(code, tLocal[0], tLocal[1]);
                int[] nor = AcceleratorLayout.rotate(code, nLocal[0], nLocal[1]);
                float cxp = o[0] + 0.5f, cyp = oy + 0.5f, czp = o[1] + 0.5f;
                float eps = 0.51f;
                pulseBand(vc, m, idx, perimeter, head, maxAlpha,
                    cxp + nor[0] * eps, cyp, czp + nor[1] * eps,
                    t[0], 0, t[1], 0, 1, 0);
                pulseBand(vc, m, idx, perimeter, head, maxAlpha,
                    cxp - nor[0] * eps, cyp, czp - nor[1] * eps,
                    t[0], 0, t[1], 0, 1, 0);
                if (y == hgt - 1)
                    pulseBand(vc, m, idx, perimeter, head, maxAlpha,
                        cxp, cyp + eps, czp,
                        t[0], 0, t[1], nor[0], 0, nor[1]);
            }
        }
        pose.popPose();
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


    /**
     * Chamber storage volumes (1.1.0): cold/ice coolant fills the
     * chamber from the floor to the exact tank fraction - a 100%
     * tank fills the whole chamber height with a bright surface.
     * Steam is a fog filling the WHOLE chamber volume at any
     * pressure; density (layer count + alpha) is proportional to
     * pressure, so full 100-bar steam is thick white fog wall to
     * wall, not a few particles. Layers swirl slowly and condense
     * denser near the cold coolant surface.
     */
    private void chamberVolumes(Ctx c, VertexConsumer vc, int n, int hgt,
            float bob, float coolant, float ice, float pressure,
            float heat, float time) {
        float hw = Math.max(0.5f, (n - 2) / 2f);
        float bottom = -(hgt - 2) / 2f - bob;
        float top = (hgt - 2) / 2f - bob;
        float height = top - bottom;
        if (coolant > 0.005f) {
            int[] rgb = coolantColour(ice);
            float fillTop = bottom + height * clamp01(coolant);
            int alpha = (int) (34 + 54 * coolant);
            boxFaces(c, vc, hw, bottom, fillTop, rgb[0], rgb[1], rgb[2], alpha);
            // Bright exact surface at the fill line (top of chamber at 100%).
            int surf = (int) (90 + 120 * coolant);
            quad(c, vc, new Vector3f(-hw, fillTop, -hw),
                new Vector3f(hw, fillTop, -hw),
                new Vector3f(hw, fillTop, hw),
                new Vector3f(-hw, fillTop, hw),
                rgb[0], rgb[1], rgb[2], surf);
        }
        if (pressure > 0.005f) {
            int layers = 4 + (int) (14 * pressure);
            int baseAlpha = (int) (10 + 95 * pressure);
            int warm = (int) (heat * 30);
            for (int i = 0; i < layers; i++) {
                float t = layers == 1 ? 0.5f : i / (float) (layers - 1);
                float y = bottom + height * t;
                float swirl = (float) Math.sin(time * 0.03f + i * 1.7f) * 0.12f;
                float inset = hw * (0.04f + 0.05f * (float) Math.sin(i * 2.3f + time * 0.02f));
                // Denser near the cold surface / floor, thinner at roof.
                float condense = coolant > 0.05f
                    ? 1f + 0.7f * (1f - Math.abs(t - coolant)) : 1f;
                int a = (int) Math.min(170, baseAlpha * (1.15f - 0.45f * t) * condense);
                quad(c, vc,
                    new Vector3f(-hw + inset + swirl, y, -hw + inset),
                    new Vector3f(hw - inset + swirl, y, -hw + inset),
                    new Vector3f(hw - inset - swirl, y, hw - inset),
                    new Vector3f(-hw + inset - swirl, y, hw - inset),
                    235, 245 - warm, 255 - warm, a);
            }
            // Fog walls so the chamber reads full from the side too.
            boxFaces(c, vc, hw * 0.99f, bottom, top,
                230, 242 - warm, 255 - warm, (int) (8 + 62 * pressure));
        }
    }

    private void boxFaces(Ctx c, VertexConsumer vc, float hw,
            float y0, float y1, int r, int g, int b, int alpha) {
        quad(c, vc, new Vector3f(-hw, y0, -hw), new Vector3f(hw, y0, -hw),
            new Vector3f(hw, y1, -hw), new Vector3f(-hw, y1, -hw), r, g, b, alpha);
        quad(c, vc, new Vector3f(hw, y0, hw), new Vector3f(-hw, y0, hw),
            new Vector3f(-hw, y1, hw), new Vector3f(hw, y1, hw), r, g, b, alpha);
        quad(c, vc, new Vector3f(-hw, y0, hw), new Vector3f(-hw, y0, -hw),
            new Vector3f(-hw, y1, -hw), new Vector3f(-hw, y1, hw), r, g, b, alpha);
        quad(c, vc, new Vector3f(hw, y0, -hw), new Vector3f(hw, y0, hw),
            new Vector3f(hw, y1, hw), new Vector3f(hw, y1, -hw), r, g, b, alpha);
    }

    private void quad(Ctx c, VertexConsumer vc, Vector3f a, Vector3f b,
            Vector3f d, Vector3f e, int r, int g, int blue, int alpha) {
        vertex(c, vc, a, r, g, blue, alpha);
        vertex(c, vc, b, r, g, blue, alpha);
        vertex(c, vc, d, r, g, blue, alpha);
        vertex(c, vc, a, r, g, blue, alpha);
        vertex(c, vc, d, r, g, blue, alpha);
        vertex(c, vc, e, r, g, blue, alpha);
    }

    private void vertex(Ctx c, VertexConsumer vc, Vector3f p, int red, int green, int blue, int alpha) {
        vc.addVertex(c.m, p.x, p.y, p.z).setColor(red, green, blue, alpha);
    }
}
