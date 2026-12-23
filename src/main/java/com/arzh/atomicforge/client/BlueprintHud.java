package com.arzh.atomicforge.client;

import com.arzh.atomicforge.AtomicForge;
import com.arzh.atomicforge.CoreBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

// Blueprint HUD: only while holding the wrench or guide book, only
// within 32 blocks of a core. Farther than that it hides completely.
// Count is perimeter blocks only (16x16 ring = 60, not 256).
@EventBusSubscriber(modid = AtomicForge.ID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public class BlueprintHud {
    private static final int RADIUS = 32;
    private static String line1;
    private static String line2;
    private static int tick;

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (++tick % 20 != 0) return;
        line1 = null;
        line2 = null;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        String held = mc.player.getMainHandItem().getItem().toString();
        boolean holding = mc.player.getMainHandItem().is(AtomicForge.WRENCH.get())
                || held.contains("patchouli");
        if (!holding) return;
        BlockPos playerPos = mc.player.blockPosition();
        BlockPos bestCore = null;
        double bestDist = Double.MAX_VALUE;
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                for (int y = -4; y <= 4; y++) {
                    BlockPos pos = playerPos.offset(x, y, z);
                    if (mc.level.getBlockState(pos).is(AtomicForge.ACCELERATOR_CORE.get())) {
                        double dist = pos.distSqr(playerPos);
                        if (dist < bestDist) {
                            bestDist = dist;
                            bestCore = pos;
                        }
                    }
                }
            }
        }
        if (bestCore == null || bestDist > RADIUS * RADIUS) return;
        // Find the ring size whose perimeter is most complete.
        int bestSize = 0;
        int bestPlaced = -1;
        int bestPerimeter = 0;
        for (int size = 7; size <= 16; size++) {
            int min = size % 2 == 1 ? -(size / 2) : -(size / 2 - 1);
            int max = min + size - 1;
            int placed = 0;
            int perimeter = 0;
            for (int x = min; x <= max; x++) {
                for (int z = min; z <= max; z++) {
                    if (x != min && x != max && z != min && z != max) continue;
                    perimeter++;
                    BlockState state = mc.level.getBlockState(bestCore.offset(x, 0, z));
                    if (state.is(AtomicForge.ACCELERATOR_COIL.get())
                            || state.is(AtomicForge.INPUT_PORT.get())
                            || state.is(AtomicForge.OUTPUT_PORT.get())
                            || state.is(AtomicForge.FLUID_OUTPUT_PORT.get())) {
                        placed++;
                    }
                }
            }
            if (placed > bestPlaced) {
                bestPlaced = placed;
                bestSize = size;
                bestPerimeter = perimeter;
            }
        }
        boolean formed = mc.level.getBlockState(bestCore).getValue(CoreBlock.FORMED);
        line1 = "Ring " + bestSize + "x" + bestSize + (formed ? " formed" : " building");
        line2 = "Perimeter " + bestPlaced + "/" + bestPerimeter
                + "  Core " + (int) Math.sqrt(bestDist) + "m";
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        if (line1 == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui) return;
        var graphics = event.getGuiGraphics();
        int w = Math.max(mc.font.width(line1), mc.font.width(line2)) + 12;
        graphics.fill(6, 6, 6 + w, 34, 0xAA171E28);
        graphics.renderOutline(6, 6, w, 28, 0xFF3FD2C0);
        graphics.drawString(mc.font, line1, 12, 10, 0xFFE8F4F2, false);
        graphics.drawString(mc.font, line2, 12, 21, 0xFF9FB4C4, false);
    }
}
