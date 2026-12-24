package com.arzh.atomicforge;
import com.arzh.atomicforge.machine.Phase7Logic;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
/** Draft tests for the pure Phase 7 machine logic. Item/fluid
 *  dependent checks (crushYield, validInput) need registries and
 *  belong in game tests, not here. */
class Phase7LogicTest {
    @Test void batchGateOrder() {
        // No input beats output-full beats no-energy.
        assertEquals(Phase7Logic.Status.NO_INPUT,
            Phase7Logic.batchGate(false, false, false));
        assertEquals(Phase7Logic.Status.OUTPUT_FULL,
            Phase7Logic.batchGate(true, false, false));
        assertEquals(Phase7Logic.Status.NO_ENERGY,
            Phase7Logic.batchGate(true, false, true));
        assertEquals(Phase7Logic.Status.RUNNING,
            Phase7Logic.batchGate(true, true, true));
    }
    @Test void statusByCodeClamps() {
        assertEquals(Phase7Logic.Status.IDLE,
            Phase7Logic.Status.byCode(-1));
        assertEquals(Phase7Logic.Status.IDLE,
            Phase7Logic.Status.byCode(999));
    }
    @Test void boilerSteamExpansion() {
        // Scalding boils twice as fast as water, steam is 10x.
        assertEquals(10, Phase7Logic.BOILER_WATER_MB_PER_TICK
            * Phase7Logic.BOILER_STEAM_PER_MB);
        assertEquals(20, Phase7Logic.BOILER_SCALDING_MB_PER_TICK
            * Phase7Logic.BOILER_STEAM_PER_MB);
        assertTrue(Phase7Logic.BOILER_MIN_TEMP_SCALDING
            < Phase7Logic.BOILER_MIN_TEMP_WATER);
    }
    @Test void lavaEnergyPerBucket() {
        int fePerMb = Phase7Logic.LAVA_FE_PER_TICK
            * Phase7Logic.LAVA_TICKS_PER_MB
            / Phase7Logic.LAVA_MB_PER_CYCLE;
        assertEquals(200, fePerMb);
        assertEquals(200_000, fePerMb * 1000); // one bucket
    }
    @Test void specValues() {
        assertEquals(100, Phase7Logic.CHILLER_FE_PER_TICK);
        assertEquals(80, Phase7Logic.CHILLER_TICKS);
        assertEquals(400, Phase7Logic.CHILLER_ICE_FE_PER_TICK);
        assertEquals(200, Phase7Logic.CHILLER_ICE_TICKS);
        assertEquals(50, Phase7Logic.coolantPerSec(7));
        assertEquals(100, Phase7Logic.coolantPerSec(11));
        assertEquals(200, Phase7Logic.coolantPerSec(16));
        assertEquals(0.1875, Phase7Logic.boilerHeatFraction(true), 1e-9);
        assertEquals(1000, Phase7Logic.PIPE_MB_PER_TICK);
        assertEquals(50, Phase7Logic.PUMP_FE_PER_TICK);
    }
}
