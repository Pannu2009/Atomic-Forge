package com.arzh.atomicforge.client;
// Phase 7 snippet - NOT compiled. Copy into src/main/java/com/arzh/atomicforge/client/
import com.arzh.atomicforge.block.AcceleratorControllerBlock;
import com.arzh.atomicforge.multiblock.AcceleratorLayout;
import com.arzh.atomicforge.multiblock.AcceleratorSize;
import com.arzh.atomicforge.registry.ModRegistries;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * Hologram blueprint preview: one translucent box per required cell,
 * coloured by what's already there. Same visual language as
 * HologramRenderer (cyan, debugQuads, no particles, no orange):
 *   cyan  (34,211,238)  missing - place a block here
 *   green (74,222,128)  correct block already placed (faint)
 *   red   (239,68,68)   wrong block here / chamber blocked
 * Interior cells are only drawn when blocked. Auto-clears when the
 * anchored controller forms. Register in ClientSetup:
 *   NeoForge.EVENT_BUS.addListener(BlueprintPreviewRenderer::onRenderStage);
 * (game bus, not mod bus - RenderLevelStageEvent is a game event.)
 */
public final class BlueprintPreviewRenderer {
    private BlueprintPreviewRenderer() {}

    public static void onRenderStage(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS)
            return;
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null || !BlueprintPreviewState.activeIn(level)) return;
        int n = BlueprintPreviewState.size();
        BlockPos anchor = BlueprintPreviewState.anchor();
        // Done building: anchored controller formed -> preview off.
        BlockState atAnchor = level.getBlockState(anchor);
        if (atAnchor.getBlock() instanceof AcceleratorControllerBlock
                && atAnchor.getValue(AcceleratorControllerBlock.FORMED)) {
            BlueprintPreviewState.clear();
            return;
        }
        AcceleratorSize tier = null;
        for (AcceleratorSize s : AcceleratorSize.values())
            if (s.size() == n) tier = s;
        if (tier == null) return;
        int cx = bestControllerX(level, tier, anchor,
            BlueprintPreviewState.facing());
        int code = facingCode(BlueprintPreviewState.facing());
        Vec3 cam = e.getCamera().getPosition();
        PoseStack pose = e.getPoseStack();
        MultiBufferSource.BufferSource buffers =
            mc.renderBuffers().bufferSource();
        VertexConsumer fill = buffers.getBuffer(RenderType.debugQuads());
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        var m = pose.last().pose();
        for (AcceleratorLayout.Cell3 cell : AcceleratorLayout.cells3d(n, cx)) {
            // Identical mapping to AcceleratorControllerBlockEntity.attempt()
            int[] o = AcceleratorLayout.rotate(code,
                cell.x() - cx, cell.z() - (n - 1));
            BlockPos pos = anchor.offset(o[0],
                cell.y() - tier.controllerLayer(), o[1]);
            BlockState st = level.getBlockState(pos);
            int[] rgba = colourFor(cell.kind(), st);
            if (rgba == null) continue;
            double s = 0.02; // inset so boxes don't z-fight placed blocks
            box(fill, m, pos.getX() + s, pos.getY() + s, pos.getZ() + s,
                pos.getX() + 1 - s, pos.getY() + 1 - s, pos.getZ() + 1 - s,
                rgba[0], rgba[1], rgba[2], rgba[3]);
            outline(lines, pose, pos, rgba[0], rgba[1], rgba[2], 200);
        }
        pose.popPose();
        buffers.endBatch(RenderType.debugQuads());
        buffers.endBatch(RenderType.lines());
    }

    /** 16x16 accepts either centre cell; preview the better-matching one. */
    private static int bestControllerX(Level level, AcceleratorSize tier,
            BlockPos anchor, Direction facing) {
        int best = tier.controllerOffsets()[0], bestScore = -1;
        for (int cx : tier.controllerOffsets()) {
            int score = 0, code = facingCode(facing), n = tier.size();
            for (AcceleratorLayout.Cell3 cell
                    : AcceleratorLayout.cells3d(n, cx)) {
                int[] o = AcceleratorLayout.rotate(code,
                    cell.x() - cx, cell.z() - (n - 1));
                BlockPos pos = anchor.offset(o[0],
                    cell.y() - tier.controllerLayer(), o[1]);
                if (colourFor(cell.kind(), level.getBlockState(pos)) != null
                        && isCorrect(cell.kind(),
                            level.getBlockState(pos))) score++;
            }
            if (score > bestScore) { bestScore = score; best = cx; }
        }
        return best;
    }

    private static boolean isCorrect(AcceleratorLayout.CellKind kind,
            BlockState st) {
        return switch (kind) {
            case FRAME -> st.is(ModRegistries.STRUCTURAL_FRAME.get());
            case COIL_OR_PORT -> ModRegistries.isCoilOrPort(st);
            case CONTROLLER -> st.is(ModRegistries.CONTROLLER.get());
            case GLASS -> st.is(com.arzh.atomicforge.registry.ModRegistries.ATOMIC_GLASS.get());
            case INTERIOR -> st.isAir() || st.canBeReplaced();
        };
    }
    private static int[] colourFor(AcceleratorLayout.CellKind kind,
            BlockState st) {
        if (kind == AcceleratorLayout.CellKind.INTERIOR)
            return isCorrect(kind, st) ? null : new int[]{239, 68, 68, 70};
        if (isCorrect(kind, st)) return new int[]{74, 222, 128, 28};
        if (st.isAir() || st.canBeReplaced())
            return new int[]{34, 211, 238, 70};
        return new int[]{239, 68, 68, 90};
    }
    private static int facingCode(Direction f) {
        // Same codes as AcceleratorControllerBlockEntity.facingCode()
        return switch (f) {
            case SOUTH -> 0; case NORTH -> 1;
            case EAST -> 2; case WEST -> 3; default -> 0;
        };
    }

    private static void box(VertexConsumer vc, org.joml.Matrix4f m,
            double x0, double y0, double z0, double x1, double y1, double z1,
            int r, int g, int b, int a) {
        float[][] v = {
            {(float) x0, (float) y0, (float) z0}, {(float) x1, (float) y0, (float) z0},
            {(float) x1, (float) y0, (float) z1}, {(float) x0, (float) y0, (float) z1},
            {(float) x0, (float) y1, (float) z0}, {(float) x1, (float) y1, (float) z0},
            {(float) x1, (float) y1, (float) z1}, {(float) x0, (float) y1, (float) z1}};
        int[][] faces = {{0,1,2,3},{4,7,6,5},{0,4,5,1},
                         {1,5,6,2},{2,6,7,3},{3,7,4,0}};
        for (int[] f : faces)
            for (int i : f)
                vc.addVertex(m, v[i][0], v[i][1], v[i][2]).setColor(r, g, b, a);
    }
    private static void outline(VertexConsumer vc, PoseStack pose,
            BlockPos pos, int r, int g, int b, int a) {
        // LevelRenderer.renderLineBox handles line normals for us.
        net.minecraft.client.renderer.LevelRenderer.renderLineBox(pose, vc,
            pos.getX() + 0.02, pos.getY() + 0.02, pos.getZ() + 0.02,
            pos.getX() + 0.98, pos.getY() + 0.98, pos.getZ() + 0.98,
            r / 255f, g / 255f, b / 255f, a / 255f);
    }
}
