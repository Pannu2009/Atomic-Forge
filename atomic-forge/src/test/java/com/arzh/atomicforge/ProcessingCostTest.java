package com.arzh.atomicforge;
import com.arzh.atomicforge.machine.CoolingLogic;
import com.arzh.atomicforge.machine.ProcessingLogic;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
/** 1.0.4: steam trickle fix, speed-upgrade cost scaling, tier speed.
 *  Pure-logic tests; the controller applies these plans per tick. */
class ProcessingCostTest {

    /** Mirror of the controller's running tick, steam side only:
     *  advance is capped at the remaining progress and the tick's
     *  steam share is paid before progress moves. Returns
     *  {ticksRun, steamDrainedMb}. Tank is refilled to ample. */
    private static long[] runRecipe(double pressureBar, int durationTicks,
            int formedSize, int speedUpgrades, double tempFactor) {
        double balance = 0, progress = 0;
        long ticks = 0, drained = 0;
        while (progress < durationTicks - 1e-9) {
            double advance = Math.min(durationTicks - progress,
                tempFactor * ProcessingLogic.speedMultiplier(formedSize, speedUpgrades));
            var plan = ProcessingLogic.planSteam(balance,
                ProcessingLogic.steamShareMb(pressureBar, advance, durationTicks),
                Integer.MAX_VALUE);
            assertTrue(plan.canRun());
            drained += plan.drainMb();
            balance = plan.newBalanceMb();
            progress += advance;
            ticks++;
            assertTrue(ticks < 1_000_000, "recipe must terminate");
        }
        assertEquals(0.0, balance, 1e-6, "no debt or credit left over");
        return new long[]{ticks, drained};
    }

    @Test void tierAndUpgradeSpeed() {
        assertEquals(1.0, ProcessingLogic.tierSpeed(7), 1e-9);
        assertEquals(1.5, ProcessingLogic.tierSpeed(11), 1e-9);
        assertEquals(2.5, ProcessingLogic.tierSpeed(16), 1e-9);
        assertEquals(1.0, ProcessingLogic.upgradeSpeed(0), 1e-9);
        assertEquals(1.75, ProcessingLogic.upgradeSpeed(3), 1e-9);
        assertEquals(4.375, ProcessingLogic.speedMultiplier(16, 3), 1e-9);
    }

    @Test void steamTotalFixedAndClamped() {
        // 100 mB = 1 bar, pressure fixed 20..100 bar.
        assertEquals(2000, ProcessingLogic.steamTotalMb(20));
        assertEquals(3500, ProcessingLogic.steamTotalMb(35));
        assertEquals(10000, ProcessingLogic.steamTotalMb(100));
        assertEquals(2000, ProcessingLogic.steamTotalMb(5));
        assertEquals(10000, ProcessingLogic.steamTotalMb(250));
        assertEquals(2000, ProcessingLogic.steamTotalMb(Double.NaN));
    }

    @Test void tricklePausesInsteadOfProgressing() {
        // 35 bar / 300 ticks at 1x: share is ~11.67 mB/tick. A 1 mB
        // trickle in the tank must not run the tick or be drained.
        double share = ProcessingLogic.steamShareMb(35, 1.0, 300);
        var plan = ProcessingLogic.planSteam(0, share, 1);
        assertFalse(plan.canRun());
        assertEquals(0, plan.drainMb());
        assertEquals(0.0, plan.newBalanceMb(), 1e-9);
        // Trickle accumulates in the tank until it covers the share;
        // only then does the tick run, paying the full share.
        int tank = 1;
        while (!ProcessingLogic.planSteam(0, share, tank).canRun()) tank++;
        assertEquals(12, tank);
        var paid = ProcessingLogic.planSteam(0, share, tank);
        assertTrue(paid.canRun());
        assertEquals(12, paid.drainMb());
    }

    @Test void debtPaidBeforeProgressAndCompletion() {
        // Migrated pre-1.0.4 debt: balance -500 mB. Even a tiny next
        // share cannot run until debt + share is covered in full.
        double share = ProcessingLogic.steamShareMb(20, 1.0, 160);
        assertFalse(ProcessingLogic.planSteam(-500, share, 500).canRun());
        var plan = ProcessingLogic.planSteam(-500, share, 513);
        assertTrue(plan.canRun());
        assertEquals(513, plan.drainMb());
        // Completion settle (share 0): output waits for the debt.
        assertFalse(ProcessingLogic.planSteam(-500, 0, 499).canRun());
        var settle = ProcessingLogic.planSteam(-500, 0, 500);
        assertTrue(settle.canRun());
        assertEquals(500, settle.drainMb());
        assertEquals(0.0, settle.newBalanceMb(), 1e-9);
    }

    @Test void fullRecipeSteamTotalExactAtEverySpeed() {
        // Same recipe, every tier/upgrade combo: faster finish, but
        // the drained steam is exactly the fixed total every time.
        for (int size : new int[]{7, 11, 16})
            for (int lvl = 0; lvl <= 3; lvl++) {
                long[] r = runRecipe(35, 300, size, lvl, 1.0);
                assertEquals(3500, r[1], size + "x lvl" + lvl);
            }
        // Durations the speed does not divide, and a hot slowdown:
        // total still exact (final tick share is capped, not rounded up).
        assertEquals(7000, runRecipe(70, 333, 11, 2, 1.0)[1]);
        assertEquals(10000, runRecipe(100, 1200, 16, 3, 1.0)[1]);
        assertEquals(2000, runRecipe(20, 160, 7, 0, 0.4)[1]);
        // Tier speed actually shortens the run.
        assertEquals(300, runRecipe(35, 300, 7, 0, 1.0)[0]);
        assertEquals(200, runRecipe(35, 300, 11, 0, 1.0)[0]);
        assertEquals(120, runRecipe(35, 300, 16, 0, 1.0)[0]);
    }

    @Test void steamRateScalesWithSpeed() {
        double base = ProcessingLogic.steamShareMb(60, 1.0, 600);
        assertEquals(base * 1.5,
            ProcessingLogic.steamShareMb(60, 1.5, 600), 1e-9);
        assertEquals(base * 2.5,
            ProcessingLogic.steamShareMb(60, 2.5, 600), 1e-9);
        assertEquals(base * 4.375,
            ProcessingLogic.steamShareMb(60, 4.375, 600), 1e-9);
    }

    @Test void energyRateScalesSoTotalNotDiscounted() {
        // 300 FE/t, 200 ticks = 60,000 FE at 7x7 with no upgrades.
        assertEquals(300, ProcessingLogic.energyPerTick(300, 7, 0, 0));
        assertEquals(450, ProcessingLogic.energyPerTick(300, 11, 0, 0));
        assertEquals(750, ProcessingLogic.energyPerTick(300, 16, 0, 0));
        long baseTotal = 300L * 200;
        // Tier totals: same (within the final partial tick).
        assertTrue(450L * runRecipe(30, 200, 11, 0, 1.0)[0] >= baseTotal);
        assertEquals(baseTotal, 750L * runRecipe(30, 200, 16, 0, 1.0)[0]);
        // Speed upgrades: rate scales with speed plus 5%/level, so the
        // total is slightly higher, never lower.
        int lvl3 = ProcessingLogic.energyPerTick(300, 7, 3, 0);
        assertEquals(604, lvl3); // 300 * 1.75 * 1.15, rounded
        long lvl3Total = (long) lvl3 * runRecipe(30, 200, 7, 3, 1.0)[0];
        assertTrue(lvl3Total > baseTotal, lvl3Total + " > " + baseTotal);
        assertTrue(lvl3Total < baseTotal * 1.25, "only slightly higher");
        // Efficiency upgrades still discount, as designed.
        assertEquals(165, ProcessingLogic.energyPerTick(300, 7, 0, 3));
    }

    @Test void coolantRateScalesSoTotalNotDiscounted() {
        assertEquals(50, ProcessingLogic.coolantRateMbPerSec(50, 7, 0, 0));
        assertEquals(150, ProcessingLogic.coolantRateMbPerSec(100, 11, 0, 0));
        assertEquals(500, ProcessingLogic.coolantRateMbPerSec(200, 16, 0, 0));
        assertEquals(88, ProcessingLogic.coolantRateMbPerSec(50, 7, 3, 0));
        // Coolant upgrade discount still applies on top.
        assertEquals(20, ProcessingLogic.coolantRateMbPerSec(50, 7, 0, 3));
        assertEquals(0, ProcessingLogic.coolantRateMbPerSec(0, 16, 3, 0));
        // Totals over a 200-tick recipe, drained via the real tick plan:
        // 11x11 at 150 mB/s for 134 ticks >= 100 mB/s for 200 ticks.
        assertTrue(coolantTotal(150, 134) >= coolantTotal(100, 200));
        assertEquals(coolantTotal(200, 200), coolantTotal(500, 80));
        assertTrue(coolantTotal(88, 115) >= coolantTotal(50, 200));
    }

    private static long coolantTotal(int rateMbPerSec, long ticks) {
        int remainder = 0;
        long drained = 0;
        for (long t = 0; t < ticks; t++) {
            var plan = CoolingLogic.planTick(rateMbPerSec, remainder);
            drained += plan.drainMb();
            remainder = plan.newRemainderMilli();
        }
        return drained;
    }
}
