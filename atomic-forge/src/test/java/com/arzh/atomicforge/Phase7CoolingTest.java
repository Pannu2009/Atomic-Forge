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
        assertEquals(602.5, CoolingLogic.tempAfterRunningTick(
            600, 7, Kind.NONE, 1.0), 1e-9);
        assertEquals(610.0, CoolingLogic.tempAfterRunningTick(
            600, 16, Kind.NONE, 1.0), 1e-9);
    }
    @Test void cooledTickCoolsTowardCoolantTemp() {
        // 1.0.6: coolant cools toward its own temperature (cold 4C,
        // ice -15C), not the old 90/40C floor it used to warm up to.
        // 7-ring cold at nominal drain, near target: net -2.5C/tick
        // plus 0.15% of the excess.
        assertEquals(20 + 2.5 - (5.0 + 0.0015 * 16),
            CoolingLogic.tempAfterRunningTick(20, 7, Kind.COLD, 1.0), 1e-9);
        // Ambient machine on cold water falls, never rises to 90C.
        double t = 20;
        for (int i = 0; i < 20; i++)
            t = CoolingLogic.tempAfterRunningTick(t, 7, Kind.COLD, 1.0);
        assertEquals(4.0, t, 1e-9);
        // Ice settles at -15C; no overshoot below coolant temp.
        assertEquals(-15.0, CoolingLogic.tempAfterRunningTick(
            -10, 16, Kind.ICE, 1.0), 1e-9);
        assertEquals(4.0, CoolingLogic.tempAfterRunningTick(
            4, 11, Kind.COLD, 1.0), 1e-9);
        // Below coolant temp, running heat warms back toward it only.
        assertEquals(-5.0, CoolingLogic.tempAfterRunningTick(
            -15, 16, Kind.COLD, 1.0), 1e-9); // 16-ring heat +10/tick, capped at coolant temp
    }
    @Test void idleCoolingDropsFullRemovalAndStops() {
        // Idle 7-ring cold: gross removal 5C/tick + proportional.
        assertEquals(100 - (5.0 + 0.0015 * 96),
            CoolingLogic.tempAfterCoolingTick(100, 7, Kind.COLD, 1.0), 1e-9);
        // Settles exactly at coolant temp, then wants no more drain.
        double t = 500;
        boolean active = false;
        for (int i = 0; i < 400
                && CoolingLogic.wantsIdleCooling(t, Kind.ICE, active); i++) {
            active = true;
            t = CoolingLogic.tempAfterCoolingTick(t, 11, Kind.ICE, 1.0);
        }
        assertEquals(-15.0, t, 1e-9);
        assertFalse(CoolingLogic.wantsIdleCooling(t, Kind.ICE, true));
        // Latch: ambient re-warm (20C) never restarts idle drain;
        // only a genuinely hot machine (>30C) starts it.
        assertFalse(CoolingLogic.wantsIdleCooling(20, Kind.COLD, false));
        assertFalse(CoolingLogic.wantsIdleCooling(30, Kind.COLD, false));
        assertTrue(CoolingLogic.wantsIdleCooling(30.1, Kind.COLD, false));
        assertTrue(CoolingLogic.wantsIdleCooling(20, Kind.COLD, true));
        assertFalse(CoolingLogic.wantsIdleCooling(500, Kind.NONE, true));
    }
    @Test void drainFractionScalesAndClamps() {
        assertEquals(0.0, CoolingLogic.drainFraction(0, 7), 1e-9);
        // Nominal 7-ring drain is 2.5 mB/tick; planTick alternates 2/3.
        assertEquals(0.8, CoolingLogic.drainFraction(2, 7), 1e-9);
        assertEquals(1.2, CoolingLogic.drainFraction(3, 7), 1e-9);
        // Max coolant upgrades (40% drain) still cool: fraction floor.
        assertEquals(0.75, CoolingLogic.drainFraction(1, 7), 1e-9);
        double t = CoolingLogic.tempAfterRunningTick(100, 7, Kind.COLD,
            1.0, CoolingLogic.drainFraction(1, 7));
        assertTrue(t < 100, "fed machine must cool, got " + t);
        // Tier/speed stacking is capped.
        assertEquals(2.5, CoolingLogic.drainFraction(100, 7), 1e-9);
    }
    @Test void extremeTempRecoveryIsCappedNotInstant() {
        // Removal capped at 12x heatGen: 7-ring cold from 100,000C
        // drops 30C/tick gross, 27.5 net -- fast, no one-tick jump.
        assertEquals(100000 + 2.5 - 30.0, CoolingLogic.tempAfterRunningTick(
            100000, 7, Kind.COLD, 1.0), 1e-9);
        // Monotonic, stable approach: never oscillates around target.
        double t = 10000, prev = t;
        for (int i = 0; i < 2000; i++) {
            t = CoolingLogic.tempAfterRunningTick(t, 11, Kind.ICE, 1.0);
            assertTrue(t <= prev && t >= -15.0, "t=" + t);
            prev = t;
        }
        assertEquals(-15.0, t, 1e-9);
    }
    @Test void latchHysteresisNoFlicker() {
        assertFalse(CoolingLogic.updateLatch(false, 999, 1000, 850));
        assertTrue(CoolingLogic.updateLatch(false, 1000, 1000, 850));
        assertTrue(CoolingLogic.updateLatch(true, 900, 1000, 850));
        assertTrue(CoolingLogic.updateLatch(true, 851, 1000, 850));
        assertFalse(CoolingLogic.updateLatch(true, 850, 1000, 850));
        assertFalse(CoolingLogic.updateLatch(false, 900, 1000, 850));
    }
    @Test void emergencyCoolingUsesRemovalModel() {
        // Overheat-latched cooling is the idle removal model (no heat
        // gen), not the old flat 2C/tick: 16-ring ice at nominal
        // drain removes 26C/tick + proportional, capped at 120.
        assertEquals(100000 - 120.0, CoolingLogic.tempAfterCoolingTick(
            100000, 16, Kind.ICE, 1.0), 1e-9);
        // 100,000 -> below the 90,000 resume point in ~84 ticks.
        double t = 100000;
        int ticks = 0;
        while (t > CoolingLogic.RESUME_C && ticks < 1000) {
            t = CoolingLogic.tempAfterCoolingTick(t, 16, Kind.ICE, 1.0);
            ticks++;
        }
        assertTrue(ticks < 100, "ticks=" + ticks);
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
    @Test void heatSlowdownAndIdleDrain() {
        assertEquals(1.0, CoolingLogic.speedFactor(100), 1e-9);
        assertEquals(0.7, CoolingLogic.speedFactor(1000), 1e-9);
        assertEquals(0.4, CoolingLogic.speedFactor(10000), 1e-9);
        assertEquals(0.1, CoolingLogic.speedFactor(100000), 1e-9);
        assertEquals(5, CoolingLogic.idleDrainFePerTick(7));
        assertEquals(20, CoolingLogic.idleDrainFePerTick(16));
        assertEquals(100000.0, CoolingLogic.MAX_TEMP_C, 1e-9);
    }
}
