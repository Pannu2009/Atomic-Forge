package com.arzh.atomicforge;
import com.arzh.atomicforge.machine.GuiEncoding;
import com.arzh.atomicforge.machine.PortCounter;
import com.arzh.atomicforge.multiblock.ComponentKind;
import com.arzh.atomicforge.recipe.AcceleratorRecipe;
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
    @Test void recipesDefinedFor7x7() {
        assertEquals(4, AcceleratorRecipe.ALL.size());
        var gold = AcceleratorRecipe.byId("iron_to_gold");
        assertNotNull(gold);
        assertEquals("minecraft:iron_ingot", gold.inputItem());
        assertEquals(8, gold.inputCount());
        assertEquals("minecraft:gold_ingot", gold.outputItem());
        assertEquals(7, gold.requiredSize());
        assertTrue(AcceleratorRecipe.validInputItems().contains("minecraft:coal"));
        assertFalse(AcceleratorRecipe.validInputItems().contains("minecraft:dirt"));
        for (var r : AcceleratorRecipe.ALL) {
            assertTrue(r.energyPerTick() > 0 && r.durationTicks() > 0);
            assertEquals(r.energyPerTick() * r.durationTicks(), r.totalEnergy());
        }
    }
    @Test void outputFitBlocksWhenFull() {
        assertTrue(AcceleratorRecipe.outputFits(
            new String[]{"", ""}, new int[]{0, 0}, 64, "minecraft:diamond", 1));
        assertTrue(AcceleratorRecipe.outputFits(
            new String[]{"minecraft:diamond", "minecraft:dirt"},
            new int[]{63, 64}, 64, "minecraft:diamond", 1));
        assertFalse(AcceleratorRecipe.outputFits(
            new String[]{"minecraft:diamond", "minecraft:dirt"},
            new int[]{64, 64}, 64, "minecraft:diamond", 1));
        assertFalse(AcceleratorRecipe.outputFits(
            new String[]{"minecraft:dirt", "minecraft:stone"},
            new int[]{1, 1}, 64, "minecraft:diamond", 1));
    }
}
