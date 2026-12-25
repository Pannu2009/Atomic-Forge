package com.arzh.atomicforge.machine;
/**
 * Pure accelerator cooling decisions (unit-tested); controller applies
 * them to tanks/temperature. Phase 7: coolant 50/100/200 mB/s by ring,
 * cold/ice grades, heat climb when dry, overheat latch with hysteresis,
 * 1:1 scalding output. No Minecraft types here on purpose.
 *
 * <p>Temperature model (1.0.6 lane C audit + fix). Before this, a cooled
 * running tick stepped toward a fixed 90C (cold) / 40C (ice) "floor" --
 * including stepping UP from ambient, so a fed machine warmed to 90C and
 * coolant never visibly lowered anything -- and an idle/paused machine
 * consumed no coolant at all, so a hot machine with a full coolant tank
 * only drifted to ambient. Now coolant consumption measurably cools
 * toward the coolant's own temperature (cold 4C, ice -15C, matching
 * ThermalFluids), running or idle:
 * <ul>
 *   <li>Heat generation while running (dry climb): 2.5 / 5 / 10 C/tick
 *       for 7 / 11 / 16 rings (50 / 100 / 200 C/s).</li>
 *   <li>Gross heat removal at the ring's nominal drain (see
 *       drainFraction): cold 2.0x heatGen, ice 2.6x heatGen per tick,
 *       plus a proportional term of 0.15% of the excess over coolant
 *       temperature per tick (3%/s of the excess), total capped at
 *       12x heatGen per tick. Net while running at nominal drain, near
 *       coolant temperature: cold -2.5 / -5 / -10 C/tick
 *       (-50 / -100 / -200 C/s), ice -4 / -8 / -16 C/tick
 *       (-80 / -160 / -320 C/s). Idle (no heat generation) the gross
 *       removal is the net drop, so e.g. a 7-ring on cold water falls
 *       5 C/tick (100 C/s) plus the proportional term.</li>
 *   <li>Removal scales with the actual mB drained that tick relative
 *       to the ring's nominal per-tick drain, clamped to [0.75, 2.5]:
 *       speed/tier scaling drains more and cools faster per tick (the
 *       per-recipe coolant total is unchanged; at base drain the
 *       fraction is already 1.5 on 11-ring and 2.5 on 16-ring from
 *       tier speed, so e.g. a 16-ring on ice removes 65 C/tick gross
 *       near target), and the 0.75 floor
 *       means even max coolant upgrades (40% drain) still remove
 *       1.5x (cold) / 1.95x (ice) heatGen -- a fed machine always
 *       cools, never heats. The upgrade discount is the paid-for
 *       benefit; coolant is still consumed and scalding output is
 *       still 1:1, so there is no free loop (cold water costs chiller
 *       FE, ice water costs more FE / crushed ice, scalding only
 *       feeds the boiler at a fuel discount).</li>
 *   <li>Temperature never overshoots past coolant temperature and
 *       coolant never warms a machine that is already at/below it
 *       (running heat may warm it back up toward, never past, the
 *       coolant temperature). Idle cooling is latched: it starts
 *       only above 30C, runs down to within 0.25C of coolant
 *       temperature, then stops -- ambient drift re-warming toward
 *       20C cannot restart it, so a cold idle machine never burns
 *       coolant forever.</li>
 * </ul>
 */
public final class CoolingLogic {
    public static final String COLD_ID = "atomicforge:cold_water";
    public static final String ICE_ID = "atomicforge:ice_water";
    public static final String SCALDING_ID = "atomicforge:scalding_water";

    public static final double OVERHEAT_C = 100000.0;
    public static final double MAX_TEMP_C = 100000.0;
    public static final double SLOW_ABOVE_C = 100.0;
    public static final double RESUME_C = 90000.0;
    /** Coolant temperatures, matching ThermalFluids fluid types. */
    public static final double COLD_TEMP_C = 4.0;
    public static final double ICE_TEMP_C = -15.0;
    /** Gross removal at nominal drain, as a multiple of heatGen. */
    public static final double COLD_REMOVAL_X = 2.0;
    public static final double ICE_REMOVAL_X = 2.6;
    /** Proportional removal: fraction of excess over coolant temp
     *  removed per tick, on top of the base removal. */
    public static final double PROPORTIONAL_PER_TICK = 0.0015;
    /** Hard cap on removal per tick, as a multiple of heatGen, so a
     *  100,000C machine recovers fast but not in one jump. */
    public static final double MAX_REMOVAL_X = 12.0;
    /** Drain-fraction clamp (see class doc). */
    public static final double MIN_DRAIN_FRACTION = 0.75;
    public static final double MAX_DRAIN_FRACTION = 2.5;
    /** Idle cooling drains only while hotter than coolant temp + this. */
    public static final double IDLE_COOL_EPSILON_C = 0.25;
    /** Idle cooling only STARTS above this temperature (latch): once
     *  started it runs down to coolant temperature, but ambient drift
     *  re-warming a cooled machine toward 20C must not restart the
     *  drain, or an idle machine would burn coolant forever. */
    public static final double IDLE_COOL_START_C = 30.0;

    public enum Kind {
        NONE(0), COLD(1), ICE(2);
        public final int code;
        Kind(int code) { this.code = code; }
        public static Kind byCode(int code) {
            for (Kind k : values()) if (k.code == code) return k;
            return NONE;
        }
    }

    private CoolingLogic() {}

    public static Kind kindOf(String fluidId) {
        if (COLD_ID.equals(fluidId)) return Kind.COLD;
        if (ICE_ID.equals(fluidId)) return Kind.ICE;
        return Kind.NONE;
    }
    public static boolean isCoolant(String fluidId) {
        return kindOf(fluidId) != Kind.NONE;
    }
    public static boolean isScalding(String fluidId) {
        return SCALDING_ID.equals(fluidId);
    }

    /** Default coolant use by formed ring size; 0 = not a ring. */
    public static int defaultRateMbPerSec(int formedSize) {
        return switch (formedSize) {
            case 7 -> 50;
            case 11 -> 100;
            case 16 -> 200;
            default -> 0;
        };
    }

    /** Heat generated per running tick, degC, by formed ring size. */
    public static double heatGenPerTick(int formedSize) {
        return switch (formedSize) {
            case 7 -> 2.5;
            case 11 -> 5.0;
            case 16 -> 10.0;
            default -> 0.0;
        };
    }

    /**
     * One tick of coolant use. Rates are per second, ticks are 1/20 s,
     * and 50 mB/s is 2.5 mB/tick, so accumulate in milli-mB: drain whole
     * mB, carry the remainder (persisted in NBT by the controller).
     * Over any 20 ticks the drain is exactly the per-second rate.
     */
    public record TickPlan(int drainMb, int newRemainderMilli) {}
    public static TickPlan planTick(int rateMbPerSec, int remainderMilli) {
        int totalMilli = remainderMilli + rateMbPerSec * 50; // mB/s -> milli-mB/tick
        return new TickPlan(totalMilli / 1000, totalMilli % 1000);
    }

    /** The temperature coolant of this grade cools toward. */
    public static double coolantTempC(Kind kind) {
        return kind == Kind.ICE ? ICE_TEMP_C : COLD_TEMP_C;
    }

    /**
     * Actual drain this tick relative to the ring's nominal per-tick
     * drain (defaultRate / 20), clamped to [0.75, 2.5] when anything
     * was drained, 0 when nothing was. Tier/speed scaling raises the
     * real drain rate above nominal; coolant upgrades lower it.
     */
    public static double drainFraction(int drainMb, int formedSize) {
        if (drainMb <= 0) return 0.0;
        double nominal = defaultRateMbPerSec(formedSize) / 20.0;
        if (nominal <= 0) return 0.0;
        return Math.max(MIN_DRAIN_FRACTION,
            Math.min(MAX_DRAIN_FRACTION, drainMb / nominal));
    }

    /**
     * Gross heat removed in one cooled tick, degC (see class doc for
     * the rates). Zero for kind NONE or no drain; never negative.
     */
    public static double coolingRemovalPerTick(double tempC, int formedSize,
            Kind kind, double drainFraction) {
        if (kind == Kind.NONE || drainFraction <= 0) return 0.0;
        double gen = heatGenPerTick(formedSize);
        if (gen <= 0) return 0.0;
        double base = gen * (kind == Kind.ICE ? ICE_REMOVAL_X : COLD_REMOVAL_X)
            * Math.max(MIN_DRAIN_FRACTION,
                Math.min(MAX_DRAIN_FRACTION, drainFraction));
        double excess = Math.max(0.0, tempC - coolantTempC(kind));
        return Math.min(gen * MAX_REMOVAL_X,
            base + PROPORTIONAL_PER_TICK * excess);
    }

    /**
     * Temperature after one running tick at nominal drain.
     * Dry (kind NONE): full heat climb. Cooled: heat generation minus
     * coolant removal, settling at coolant temperature, never above
     * it once reached and never warmed by the coolant itself.
     */
    public static double tempAfterRunningTick(double tempC, int formedSize,
            Kind kind, double heatMultiplier) {
        return tempAfterRunningTick(tempC, formedSize, kind,
            heatMultiplier, 1.0);
    }

    /** As above, with the tick's actual drain fraction. */
    public static double tempAfterRunningTick(double tempC, int formedSize,
            Kind kind, double heatMultiplier, double drainFraction) {
        double gen = heatGenPerTick(formedSize) * heatMultiplier;
        if (kind == Kind.NONE || drainFraction <= 0) return tempC + gen;
        double target = coolantTempC(kind);
        if (tempC <= target) {
            // Already at/below coolant temperature: running heat may
            // warm it back toward the target, never past it, and the
            // coolant itself never warms it.
            return Math.min(target, tempC + gen);
        }
        double removal = coolingRemovalPerTick(tempC, formedSize, kind,
            drainFraction);
        return Math.max(target, tempC + gen - removal);
    }

    /**
     * Temperature after one non-running cooled tick (idle, paused or
     * overheat-latched): no heat generation, so the full removal is
     * the drop, settling at coolant temperature. Caller only drains
     * coolant for this while tempC is above target + epsilon.
     */
    public static double tempAfterCoolingTick(double tempC, int formedSize,
            Kind kind, double drainFraction) {
        if (kind == Kind.NONE || drainFraction <= 0) return tempC;
        double target = coolantTempC(kind);
        if (tempC <= target) return tempC;
        return Math.max(target, tempC - coolingRemovalPerTick(
            tempC, formedSize, kind, drainFraction));
    }

    /**
     * True while idle cooling should drain coolant this tick.
     * {@code active} is the caller's latch: cooling starts only above
     * IDLE_COOL_START_C, then continues until coolant temperature.
     */
    public static boolean wantsIdleCooling(double tempC, Kind kind,
            boolean active) {
        if (kind == Kind.NONE) return false;
        if (tempC <= coolantTempC(kind) + IDLE_COOL_EPSILON_C) return false;
        return active || tempC > IDLE_COOL_START_C;
    }

    /**
     * Overheat latch with hysteresis: sets at/above overheatC, clears
     * at/below resumeC, holds state in between (no run/pause flicker).
     * Caller validates resumeC < overheatC (config clamp).
     */
    public static boolean updateLatch(boolean latched, double tempC,
            double overheatC, double resumeC) {
        if (!latched && tempC >= overheatC) return true;
        if (latched && tempC <= resumeC) return false;
        return latched;
    }

    /** A tick is cooled only if the full tick amount can be drained;
     *  a trickle must not give full cooling. */
    public static boolean canCool(int coolantMb, TickPlan plan) {
        return plan.drainMb() > 0 && coolantMb >= plan.drainMb();
    }

    /** Scalding-blocked: coolant is ready but the scalding fill cannot
     *  take the full tick amount (tank full or foreign fluid). The
     *  controller pauses and consumes nothing. */
    public static boolean scaldingBlocked(int coolantMb, int scaldingSpaceMb,
            TickPlan plan) {
        return canCool(coolantMb, plan) && scaldingSpaceMb < plan.drainMb();
    }

    /** Progress multiplier above 100C: 1.0 at 100C, 0.5 at 1000C,
     *  0.25 at 10000C, 0.1 at 100000C (log scale). Coolant prevents it. */
    public static double speedFactor(double tempC) {
        if (tempC <= SLOW_ABOVE_C) return 1.0;
        double f = 1.0 - 0.3 * Math.log10(tempC / SLOW_ABOVE_C);
        return Math.max(0.1, Math.min(1.0, f));
    }
    // ---- Free-size (1.1.0) speed-based overloads ----
    public static int defaultRateMbPerSecAtSpeed(double speed) {
        return com.arzh.atomicforge.multiblock.FreeSizeLogic.coolantRateMbPerSec(50, speed);
    }
    public static double heatGenPerTickAtSpeed(double speed) {
        return com.arzh.atomicforge.multiblock.FreeSizeLogic.heatGenPerTick(speed);
    }
    public static double drainFractionAtSpeed(int drainMb, double speed) {
        if (drainMb <= 0) return 0.0;
        double nominal = defaultRateMbPerSecAtSpeed(speed) / 20.0;
        if (nominal <= 0) return 0.0;
        return Math.max(MIN_DRAIN_FRACTION, Math.min(MAX_DRAIN_FRACTION, drainMb / nominal));
    }
    public static double coolingRemovalPerTickAtSpeed(double tempC, double speed,
            Kind kind, double drainFraction) {
        if (kind == Kind.NONE || drainFraction <= 0) return 0.0;
        double gen = heatGenPerTickAtSpeed(speed);
        double base = gen * (kind == Kind.ICE ? ICE_REMOVAL_X : COLD_REMOVAL_X)
            * Math.max(MIN_DRAIN_FRACTION, Math.min(MAX_DRAIN_FRACTION, drainFraction));
        double excess = Math.max(0.0, tempC - coolantTempC(kind));
        return Math.min(gen * MAX_REMOVAL_X, base + PROPORTIONAL_PER_TICK * excess);
    }
    public static double tempAfterRunningTickAtSpeed(double tempC, double speed,
            Kind kind, double drainFraction) {
        double gen = heatGenPerTickAtSpeed(speed);
        if (kind == Kind.NONE || drainFraction <= 0) return tempC + gen;
        double target = coolantTempC(kind);
        if (tempC <= target) return Math.min(target, tempC + gen);
        return Math.max(target, tempC + gen
            - coolingRemovalPerTickAtSpeed(tempC, speed, kind, drainFraction));
    }
    public static double tempAfterCoolingTickAtSpeed(double tempC, double speed,
            Kind kind, double drainFraction) {
        if (kind == Kind.NONE || drainFraction <= 0) return tempC;
        double target = coolantTempC(kind);
        if (tempC <= target) return tempC;
        return Math.max(target, tempC
            - coolingRemovalPerTickAtSpeed(tempC, speed, kind, drainFraction));
    }
    public static int idleDrainFePerTickAtSpeed(double speed) {
        return com.arzh.atomicforge.multiblock.FreeSizeLogic.idleDrainFePerTick(speed);
    }
    public static int idleDrainFePerTick(int formedSize) {
        return switch (formedSize) { case 7 -> 5; case 11 -> 10; case 16 -> 20; default -> 0; };
    }
}
