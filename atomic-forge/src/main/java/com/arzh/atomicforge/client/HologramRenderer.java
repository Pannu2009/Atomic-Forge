package com.arzh.atomicforge.client;
import com.arzh.atomicforge.block.AcceleratorControllerBlock;
import com.arzh.atomicforge.blockentity.AcceleratorControllerBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
/**
 * Hologram energy orb in the central chamber of a formed 3D accelerator
 * (vision image): translucent cyan sphere, rotating orbit rings, bright
 * cyan-white core. Cheap geometry, no particles. Brighter/pulsing while a
 * recipe is running.
 */
public class HologramRenderer
        implements BlockEntityRenderer<AcceleratorControllerBlockEntity> {
    public HologramRenderer(BlockEntityRendererProvider.Context ctx) {}
    @Override public boolean shouldRenderOffScreen(
            AcceleratorControllerBlockEntity be) { return true; }
    @Override public int getViewDistance() { return 128; }
    @Override public net.minecraft.world.phys.AABB getRenderBoundingBox(
            AcceleratorControllerBlockEntity be) {
        return new net.minecraft.world.phys.AABB(be.getBlockPos()).inflate(18);
    }
    @Override public void render(AcceleratorControllerBlockEntity be,
            float partial, PoseStack pose, MultiBufferSource buffers,
            int light, int overlay) {
        int n = be.formedSize();
        if (n == 0 || be.getLevel() == null) return;
        if (!be.getBlockState().hasProperty(AcceleratorControllerBlock.FORMED)
                || !be.getBlockState().getValue(AcceleratorControllerBlock.FORMED))
            return;
        Direction facing = be.getBlockState()
            .getValue(HorizontalDirectionalBlock.FACING);
        // Chamber centre relative to controller (front-centre, first coil
        // layer): orb floats at structure mid-height above the coil ring.
        double back = (n - 1) / 2.0;
        double cx = 0.5, cz = 0.5;
        switch (facing) {
            case SOUTH -> cz -= back;
            case NORTH -> cz += back;
            case EAST -> cx -= back;
            case WEST -> cx += back;
            default -> { }
        }
        double time = be.getLevel().getGameTime() + partial;
        boolean running = !be.activeRecipeId().isEmpty();
        double radius = switch (n) { case 7 -> 1.15; case 11 -> 1.8;
            case 16 -> 2.6; default -> 1.0; };
        radius *= 1.0 + 0.05 * Math.sin(time * (running ? 0.35 : 0.12));
        int alpha = running ? 150 : 90;
        pose.pushPose();
        double dy = switch (n) { case 7 -> 1.5; case 11 -> 2.5;
            case 16 -> 3.5; default -> 0.5; };
        pose.translate(cx, dy, cz);
        VertexConsumer vc = buffers.getBuffer(RenderType.debugQuads());
        sphere(pose, vc, radius, 34, 211, 238, alpha);
        sphere(pose, vc, radius * 0.45, 190, 250, 255, running ? 200 : 120);
        // Both rings tumble a full 360 around the orb (opposite
        // directions), with marker nodes so the rotation is visible.
        double spin = (time * (running ? 4.0 : 2.0)) % 360.0;
        ring(pose, vc, radius * 1.45, spin, spin * 0.7, 34, 211, 238, 190);
        ring(pose, vc, radius * 1.7, -spin * 0.8, -spin, 125, 240, 255, 140);
        pose.popPose();
    }
    private void sphere(PoseStack pose, VertexConsumer vc, double r,
            int red, int green, int blue, int alpha) {
        int lat = 10, lon = 14;
        var m = pose.last().pose();
        for (int i = 0; i < lat; i++) {
            double t0 = Math.PI * i / lat, t1 = Math.PI * (i + 1) / lat;
            for (int j = 0; j < lon; j++) {
                double p0 = 2 * Math.PI * j / lon, p1 = 2 * Math.PI * (j + 1) / lon;
                quad(vc, m, r, t0, p0, t1, p1, red, green, blue, alpha);
            }
        }
    }
    private void quad(VertexConsumer vc, org.joml.Matrix4f m, double r,
            double t0, double p0, double t1, double p1,
            int red, int green, int blue, int alpha) {
        vertex(vc, m, r, t0, p0, red, green, blue, alpha);
        vertex(vc, m, r, t1, p0, red, green, blue, alpha);
        vertex(vc, m, r, t1, p1, red, green, blue, alpha);
        vertex(vc, m, r, t0, p1, red, green, blue, alpha);
    }
    private void vertex(VertexConsumer vc, org.joml.Matrix4f m, double r,
            double theta, double phi, int red, int green, int blue, int alpha) {
        float x = (float) (r * Math.sin(theta) * Math.cos(phi));
        float y = (float) (r * Math.cos(theta));
        float z = (float) (r * Math.sin(theta) * Math.sin(phi));
        vc.addVertex(m, x, y, z).setColor(red, green, blue, alpha);
    }
    /** Orbit ring tumbling 360 degrees around the orb, with 4 marker
     *  nodes riding it so the rotation reads clearly. */
    private void ring(PoseStack pose, VertexConsumer vc, double r,
            double spinDeg, double tumbleDeg, int red, int green, int blue,
            int alpha) {
        pose.pushPose();
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees((float) spinDeg));
        pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees((float) tumbleDeg));
        pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees((float) (spinDeg * 0.5)));
        var m = pose.last().pose();
        int seg = 48; double w = 0.045;
        for (int i = 0; i < seg; i++) {
            double a0 = 2 * Math.PI * i / seg, a1 = 2 * Math.PI * (i + 1) / seg;
            int a = alpha;
            vc.addVertex(m, (float) ((r - w) * Math.cos(a0)), 0,
                (float) ((r - w) * Math.sin(a0))).setColor(red, green, blue, a);
            vc.addVertex(m, (float) ((r + w) * Math.cos(a0)), 0,
                (float) ((r + w) * Math.sin(a0))).setColor(red, green, blue, a);
            vc.addVertex(m, (float) ((r + w) * Math.cos(a1)), 0,
                (float) ((r + w) * Math.sin(a1))).setColor(red, green, blue, a);
            vc.addVertex(m, (float) ((r - w) * Math.cos(a1)), 0,
                (float) ((r - w) * Math.sin(a1))).setColor(red, green, blue, a);
        }
        // Marker nodes at 0/90/180/270 degrees on the ring.
        double s = 0.11;
        for (int k = 0; k < 4; k++) {
            double ang = Math.PI / 2 * k;
            float cx = (float) (r * Math.cos(ang)), cz = (float) (r * Math.sin(ang));
            vc.addVertex(m, cx - (float) s, (float) -s, cz).setColor(220, 250, 255, 230);
            vc.addVertex(m, cx + (float) s, (float) -s, cz).setColor(220, 250, 255, 230);
            vc.addVertex(m, cx + (float) s, (float) s, cz).setColor(220, 250, 255, 230);
            vc.addVertex(m, cx - (float) s, (float) s, cz).setColor(220, 250, 255, 230);
        }
        pose.popPose();
    }
}
