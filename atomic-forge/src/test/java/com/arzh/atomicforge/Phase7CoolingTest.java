package com.arzh.atomicforge;
import com.arzh.atomicforge.machine.CoolingLogic;
import com.arzh.atomicforge.machine.CoolingLogic.Kind;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
/** Phase 7 cooling: pure-logic tests, same style as Phase*LogicTest. */
class Phase7CoolingTest {
    @Test void ratesByRing() {
        assertEquals(50, CoolingLogic.defaultRateMbPerSec(7));
        assertEquals(100, CoolingLogic.defaultRateMbPerSec(11));
        assertEquals(200, CoolingLogic.defaultRateMbPerSec(16));
        assertEquals(0, CoolingLogic.defaultRateMbPerSec(0));
    }
    @Test void twentyTicksDrainExactlyTheRate() {
        for (int rate : new int[]{50, 100, 200}) {
            int remainder = 0, drained = 0;
            for (int t = 0; t < 20; t++) {
                var plan = CoolingLogic.planTick(rate, remainder);
                drained += plan.drainMb();
                remainder = plan.newRemainderMilli();
            }
            assertEquals(rate, drained, "rate " + rate);
            assertEquals(0, remainder, "rate " + rate);
        }
    }
    @Test void fractionalTickAlternatesTwoAndThree() {
        var a = CoolingLogic.planTick(50, 0);
        assertEquals(2, a.drainMb());
        var b = CoolingLogic.planTick(50, a.newRemainderMilli());
        assertEquals(3, b.drainMb());
        assertEquals(0, b.newRemainderMilli());
    }
    @Test void kindsFromIds() {
        assertEquals(Kind.COLD, CoolingLogic.kindOf("atomicforge:cold_water"));
        assertEquals(Kind.ICE, CoolingLogic.kindOf("atomicforge:ice_water"));
        assertEquals(Kind.NONE, CoolingLogic.kindOf("minecraft:water"));
        assertEquals(Kind.NONE, CoolingLogic.kindOf(""));
        assertTrue(CoolingLogic.isScalding("atomicforge:scalding_water"));
        assertFalse(CoolingLogic.isCoolant("atomicforge:scalding_water"));
    }
    @Test void dryTickClimbsByRingHeat() {
        assertEquals(600.60, CoolingLogic.tempAfterRunningTick(
            600, 7, Kind.NONE, 1.0), 1e-9);
        assertEquals(601.30, CoolingLogic.tempAfterRunningTick(
            600, 16, Kind.NONE, 1.0), 1e-9);
    }
    @Test void cooledTickSettlesAtFloorNeverJumps() {
        // Cold: 0.15/tick toward 400 from either side.
        assertEquals(899.85, CoolingLogic.tempAfterRunningTick(
            900, 11, Kind.COLD, 1.0), 1e-9);
        assertEquals(20.15, CoolingLogic.tempAfterRunningTick(
            20, 11, Kind.COLD, 1.0), 1e-9);
        assertEquals(400.0, CoolingLogic.tempAfterRunningTick(
            400, 11, Kind.COLD, 1.0), 1e-9);
        // Ice: faster, lower floor; clamps exactly at the floor.
        assertEquals(100.0, CoolingLogic.tempAfterRunningTick(
            100.5, 16, Kind.ICE, 1.0), 1e-9);
    }
    @Test void latchHysteresisNoFlicker() {
        assertFalse(CoolingLogic.updateLatch(false, 999, 1000, 850));
        assertTrue(CoolingLogic.updateLatch(false, 1000, 1000, 850));
        assertTrue(CoolingLogic.updateLatch(true, 900, 1000, 850));
        assertTrue(CoolingLogic.updateLatch(true, 851, 1000, 850));
        assertFalse(CoolingLogic.updateLatch(true, 850, 1000, 850));
        assertFalse(CoolingLogic.updateLatch(false, 900, 1000, 850));
    }
    @Test void emergencyCoolingRate() {
        // 1000 -> 850 at 2.0/tick = 75 ticks = 3.75 s.
        double t = 1000;
        for (int i = 0; i < 75; i++)
            t = CoolingLogic.tempAfterEmergencyTick(t);
        assertEquals(850.0, t, 1e-9);
    }
    @Test void partialCoolantIsDryTick() {
        var plan = CoolingLogic.planTick(200, 0); // needs 10 mB
        assertFalse(CoolingLogic.canCool(9, plan));
        assertTrue(CoolingLogic.canCool(10, plan));
    }
    @Test void scaldingBlockedOnlyWhenCoolantReady() {
        var plan = CoolingLogic.planTick(100, 0); // needs 5 mB
        assertTrue(CoolingLogic.scaldingBlocked(100, 4, plan));
        assertFalse(CoolingLogic.scaldingBlocked(100, 5, plan));
        // No coolant: dry-run/heat path, not a scalding pause.
        assertFalse(CoolingLogic.scaldingBlocked(0, 0, plan));
    }
}
