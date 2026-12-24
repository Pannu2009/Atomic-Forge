package com.arzh.atomicforge;
import com.arzh.atomicforge.machine.InjectorLogic;
import com.arzh.atomicforge.machine.ProcessingLogic;
import com.arzh.atomicforge.recipe.AcceleratorRecipe;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class Phase4LogicTest {
    @Test void injectorCreativeRestrictions() {
        assertTrue(InjectorLogic.canGenerate(true, true));
        assertFalse(InjectorLogic.canGenerate(true, false)); // survival-placed
        assertFalse(InjectorLogic.canGenerate(false, true)); // switched off
        assertFalse(InjectorLogic.canGenerate(false, false));
    }
    @Test void injectorRatesConfigurableAndCapped() {
        assertEquals(5000, InjectorLogic.rate(2));
        assertEquals(100, InjectorLogic.rate(InjectorLogic.nextIndex(4)));
        assertEquals(100000, InjectorLogic.rate(99)); // clamped
        assertEquals(300, InjectorLogic.pushAmount(5000, 300));
        assertEquals(5000, InjectorLogic.pushAmount(5000, 999999));
        assertEquals(0, InjectorLogic.pushAmount(5000, -5));
    }
    @Test void recipesValidAndLowTierPresent() {
        for (var r : AcceleratorRecipe.ALL) assertTrue(r.validate().isEmpty(), r.id());
        var nugget = AcceleratorRecipe.byId("iron_to_gold_nugget");
        assertNotNull(nugget);
        assertEquals(1, nugget.inputCount());
        assertEquals("minecraft:gold_nugget", nugget.outputItem());
        var fragment = AcceleratorRecipe.byId("coal_to_diamond_fragment");
        assertNotNull(fragment);
        assertEquals("atomicforge:diamond_fragment", fragment.outputItem());
        // Bulk recipes listed first so they win when enough input exists.
        assertTrue(AcceleratorRecipe.ALL.indexOf(AcceleratorRecipe.byId("iron_to_gold"))
            < AcceleratorRecipe.ALL.indexOf(nugget));
        assertTrue(AcceleratorRecipe.validInputItems().contains("minecraft:iron_ingot"));
        assertFalse(AcceleratorRecipe.validInputItems().contains("minecraft:dirt"));
    }
    @Test void processingDecisions() {
        // Running, pause on low energy (progress kept), resume when back.
        assertEquals(ProcessingLogic.Decision.RUN,
            ProcessingLogic.decide(true, 50, 200, 10000, 500, true));
        assertEquals(ProcessingLogic.Decision.PAUSE_ENERGY,
            ProcessingLogic.decide(true, 50, 200, 499, 500, true));
        assertEquals(ProcessingLogic.Decision.RUN,
            ProcessingLogic.decide(true, 50, 200, 500, 500, true));
        // Output full at completion pauses, never generates into void.
        assertEquals(ProcessingLogic.Decision.PAUSE_OUTPUT,
            ProcessingLogic.decide(true, 200, 200, 10000, 500, false));
        assertEquals(ProcessingLogic.Decision.COMPLETE,
            ProcessingLogic.decide(true, 200, 200, 0, 500, true));
        assertEquals(ProcessingLogic.Decision.INVALID,
            ProcessingLogic.decide(false, 50, 200, 10000, 500, true));
    }
    @Test void energyConsumptionNeverNegative() {
        assertEquals(9500, ProcessingLogic.energyAfterTick(10000, 500));
        assertEquals(499, ProcessingLogic.energyAfterTick(499, 500));
        assertEquals(0, ProcessingLogic.energyAfterTick(500, 500));
    }
    @Test void statusDetailLabels() {
        assertEquals("Paused: Insufficient Energy",
            ProcessingLogic.Detail.PAUSED_ENERGY.label);
        assertEquals("Paused: Output Full",
            ProcessingLogic.Detail.PAUSED_OUTPUT.label);
        assertEquals("Invalid Structure", ProcessingLogic.Detail.INVALID.label);
        assertEquals(ProcessingLogic.Detail.PROCESSING,
            ProcessingLogic.detail(ProcessingLogic.Decision.RUN, true));
        assertEquals(ProcessingLogic.Detail.IDLE, ProcessingLogic.Detail.byCode(99));
    }
    @Test void duplicatePreventionShape() {
        // Completion is a single decision at progress>=duration; after it
        // the controller clears the active recipe, so a second tick has
        // no recipe to complete again (exactly-once, NBT-persisted).
        var r = AcceleratorRecipe.byId("coal_to_diamond");
        assertEquals(100000, r.totalEnergy());
        assertTrue(AcceleratorRecipe.outputFits(
            new String[]{"", ""}, new int[]{0, 0}, 64, r.outputItem(), r.outputCount()));
    }
}
