package com.arzh.atomicforge;
import com.arzh.atomicforge.machine.GuiEncoding;
import com.arzh.atomicforge.machine.Membership;
import com.arzh.atomicforge.machine.PortCounter;
import com.arzh.atomicforge.multiblock.ComponentKind;
import com.arzh.atomicforge.recipe.TransmutationRecipe;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class Phase3LogicTest {
    @Test void portCountsActualComponents() {
        var counts = PortCounter.count(List.of(
            ComponentKind.ENERGY_PORT, ComponentKind.ENERGY_PORT,
            ComponentKind.ITEM_INPUT_PORT, ComponentKind.ITEM_OUTPUT_PORT,
            ComponentKind.FLUID_INPUT_PORT, ComponentKind.FLUID_OUTPUT_PORT,
            ComponentKind.COIL, ComponentKind.FRAME));
        assertEquals(2, counts.get(ComponentKind.ENERGY_PORT));
        assertEquals(1, counts.get(ComponentKind.ITEM_INPUT_PORT));
        assertEquals(1, counts.get(ComponentKind.ITEM_OUTPUT_PORT));
        assertEquals(1, counts.get(ComponentKind.FLUID_INPUT_PORT));
        assertEquals(1, counts.get(ComponentKind.FLUID_OUTPUT_PORT));
        assertFalse(counts.containsKey(ComponentKind.COIL));
    }
    @Test void guiEncodingSurvivesShortSync() {
        for (int fe : new int[]{0, 999, 1000, 123456, 4000000}) {
            int hi = GuiEncoding.energyHigh(fe), lo = GuiEncoding.energyLow(fe);
            assertTrue(hi <= Short.MAX_VALUE && lo <= Short.MAX_VALUE);
            assertEquals(fe, GuiEncoding.decodeEnergy(hi, lo));
        }
        assertEquals(64000, GuiEncoding.decodeFluid(GuiEncoding.fluid(64000)));
        assertTrue(GuiEncoding.fluid(64000) <= Short.MAX_VALUE);
    }
    @Test void membershipOrphansUnlinked() {
        // Audit B4: cells no longer in the structure are orphans.
        assertEquals(List.of("c", "d"),
            Membership.orphans(List.of("a", "b", "c", "d"), List.of("a", "b")));
        assertTrue(Membership.orphans(List.of("a"), List.of("a", "b")).isEmpty());
        assertFalse(Membership.changed(List.of("a", "b"), List.of("b", "a")));
        assertTrue(Membership.changed(List.of("a", "b"), List.of("a", "c")));
        assertTrue(Membership.changed(List.of("a"), List.of("a", "b")));
    }
    @Test void guiTextCompact() {
        assertEquals("64000/64000 mB", GuiEncoding.fluidText(64000, 64000));
        assertEquals("0/4000000 FE", GuiEncoding.energyText(0, 4000000));
        // Longest fluid line fits the 160px info column (~6px/char).
        assertTrue(("Fluid out: " + GuiEncoding.fluidText(64000, 64000)).length() * 6 <= 170);
    }
    @Test void outputFitBlocksWhenFull() {
        assertTrue(TransmutationRecipe.outputFits(
            new String[]{"", ""}, new int[]{0, 0}, 64, "minecraft:diamond", 1));
        assertTrue(TransmutationRecipe.outputFits(
            new String[]{"minecraft:diamond", "minecraft:dirt"},
            new int[]{63, 64}, 64, "minecraft:diamond", 1));
        assertFalse(TransmutationRecipe.outputFits(
            new String[]{"minecraft:diamond", "minecraft:dirt"},
            new int[]{64, 64}, 64, "minecraft:diamond", 1));
        assertFalse(TransmutationRecipe.outputFits(
            new String[]{"minecraft:dirt", "minecraft:stone"},
            new int[]{1, 1}, 64, "minecraft:diamond", 1));
    }
}
