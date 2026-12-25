package com.arzh.atomicforge;
import com.arzh.atomicforge.machine.CooldownGate;
import com.arzh.atomicforge.machine.DirtyThrottle;
import com.arzh.atomicforge.machine.RecipeIndex;
import com.arzh.atomicforge.machine.StructureBounds;
import com.arzh.atomicforge.multiblock.AcceleratorLayout;
import com.arzh.atomicforge.multiblock.AcceleratorSize;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
/** Lane B (1.0.4): performance + revalidation pure logic. */
class LaneBLogicTest {
    @Test void recipeIndexByIdAndInput() {
        var index = RecipeIndex.<String, String, String>build(List.of(
            new RecipeIndex.Entry<>("copper_to_redstone",
                List.of("minecraft:copper_ingot", "mod:copper_ingot"),
                "redstone"),
            new RecipeIndex.Entry<>("copper_to_iron",
                List.of("minecraft:copper_ingot"), "iron"),
            new RecipeIndex.Entry<>("iron_to_gold",
                List.of("minecraft:iron_ingot", "minecraft:iron_ingot"),
                "gold")));
        assertEquals(List.of("redstone", "iron", "gold"), index.all());
        assertEquals("iron", index.byId("copper_to_iron"));
        assertNull(index.byId("missing"));
        assertNull(index.byId(null));
        // Tag-expanded inputs: both copper variants find the recipe,
        // catalogue order preserved for shared inputs.
        assertEquals(List.of("redstone", "iron"),
            index.forInput("minecraft:copper_ingot"));
        assertEquals(List.of("redstone"),
            index.forInput("mod:copper_ingot"));
        // Duplicate input within one entry indexed once.
        assertEquals(List.of("gold"), index.forInput("minecraft:iron_ingot"));
        assertTrue(index.forInput("minecraft:dirt").isEmpty());
        assertFalse(index.isEmpty());
        assertTrue(RecipeIndex.<String, String, String>build(List.of())
            .isEmpty());
    }
    @Test void dirtyThrottleCoalescesAndFlushes() {
        DirtyThrottle t = new DirtyThrottle();
        assertTrue(t.mark(0, false));        // first change flushes
        assertFalse(t.mark(1, false));       // inside interval: pending
        assertFalse(t.mark(5, false));
        assertTrue(t.pending());
        assertFalse(t.tick(9));
        assertTrue(t.tick(10));              // interval elapsed
        assertFalse(t.pending());
        assertFalse(t.tick(11));             // nothing owed
        assertFalse(t.mark(12, false));
        assertTrue(t.mark(13, true));        // discrete change forces
        assertFalse(t.pending());
        assertFalse(t.mark(14, false));
        assertTrue(t.flushNow(15));          // unload flush
        assertFalse(t.flushNow(16));
        // Time moving backwards never locks the mark out.
        assertFalse(t.mark(20, false));
        assertTrue(t.tick(3));
    }
    @Test void cooldownGateFiveTicksPerPlayer() {
        CooldownGate<String> gate = new CooldownGate<>(5);
        assertTrue(gate.tryAcquire("a", 100));
        assertFalse(gate.tryAcquire("a", 101));
        assertFalse(gate.tryAcquire("a", 104));
        assertTrue(gate.tryAcquire("b", 101));   // other player free
        assertTrue(gate.tryAcquire("a", 105));   // exactly 5 ticks later
        assertFalse(gate.tryAcquire("a", 109));
        assertTrue(gate.tryAcquire("a", 50));    // time went backwards
    }
    @Test void structureBoundsCoverEveryCellOfEveryTier() {
        for (AcceleratorSize size : AcceleratorSize.values()) {
            int n = size.size();
            for (int cx : size.controllerOffsets())
                for (int facing = 0; facing < 4; facing++)
                    for (AcceleratorLayout.Cell3 cell
                            : AcceleratorLayout.cells3d(n, cx)) {
                        int[] o = AcceleratorLayout.rotate(facing,
                            cell.x() - cx, cell.z() - (n - 1));
                        int dy = cell.y() - size.controllerLayer();
                        assertTrue(StructureBounds.contains(
                                facing, o[0], dy, o[1]),
                            size + " facing " + facing + " cell " + cell);
                    }
        }
    }
    @Test void structureBoundsExcludeOutside() {
        // South-facing controller: ring extends north (dz <= 0).
        assertTrue(StructureBounds.contains(0, 0, 0, 0));     // controller
        assertTrue(StructureBounds.contains(0, 0, 7, -15));   // 16-tier roof
        assertTrue(StructureBounds.contains(0, -8, -1, -15)); // floor corner
        assertFalse(StructureBounds.contains(0, 0, 0, 1));    // behind it
        assertFalse(StructureBounds.contains(0, 9, 0, -7));   // too wide
        assertFalse(StructureBounds.contains(0, 0, 8, -7));   // above roof
        assertFalse(StructureBounds.contains(0, 0, -2, -7));  // below floor
        assertFalse(StructureBounds.contains(0, 0, 0, -16));  // too deep
        // North-facing mirrors the footprint.
        assertTrue(StructureBounds.contains(1, 0, 0, 15));
        assertFalse(StructureBounds.contains(1, 0, 0, -1));
        // East/west rotate it sideways.
        assertTrue(StructureBounds.contains(2, -15, 0, 0));
        assertFalse(StructureBounds.contains(2, 1, 0, 0));
        assertTrue(StructureBounds.contains(3, 15, 0, 0));
        assertFalse(StructureBounds.contains(3, -1, 0, 0));
        assertFalse(StructureBounds.contains(9, 0, 0, 0));
    }
}
