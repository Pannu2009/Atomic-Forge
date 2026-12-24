package com.arzh.atomicforge.machine;
/**
 * Pure accelerator cooling decisions (unit-tested); controller applies
 * them to tanks/temperature. Phase 7: coolant 50/100/200 mB/s by ring,
 * cold/ice grades, heat climb when dry, overheat latch with hysteresis,
 * 1:1 scalding output. No Minecraft types here on purpose.
 */
public final class CoolingLogic {
    public static final String COLD_ID = "atomicforge:cold_water";
    public static final String ICE_ID = "atomicforge:ice_water";
    public static final String SCALDING_ID = "atomicforge:scalding_water";

    public static final double OVERHEAT_C = 100000.0;
    public static final double MAX_TEMP_C = 100000.0;
    public static final double SLOW_ABOVE_C = 100.0;
    public static final double RESUME_C = 90000.0;
    public static final double COLD_FLOOR_C = 90.0;
    public static final double ICE_FLOOR_C = 40.0;
    /** Emergency cool-down while overheat-latched, degC per tick. */
    public static final double EMERGENCY_COOL_PER_TICK = 2.0;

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

    /**
     * Temperature after one running tick.
     * Dry (kind NONE): full heat climb.
     * Cooled: move toward the grade's operating floor (cold 400, ice 100)
     *   - cold steps 0.15 degC/tick, ice steps heatGen*1.2 - so a fed
     *   machine settles at its floor and an ice-fed machine carries a
     *   much larger dry-run buffer. Warm-up from ambient toward the
     *   floor uses the same step; no instant jumps either way.
     */
    public static double tempAfterRunningTick(double tempC, int formedSize,
            Kind kind, double heatMultiplier) {
        double gen = heatGenPerTick(formedSize) * heatMultiplier;
        if (kind == Kind.NONE) return tempC + gen;
        double floor = kind == Kind.ICE ? ICE_FLOOR_C : COLD_FLOOR_C;
        double step = kind == Kind.ICE ? gen * 1.5 : gen * 1.15;
        if (tempC > floor) return Math.max(floor, tempC - step);
        if (tempC < floor) return Math.min(floor, tempC + step);
        return tempC;
    }

    /** Temperature after one emergency-cooling tick (latched pause). */
    public static double tempAfterEmergencyTick(double tempC) {
        return tempC - EMERGENCY_COOL_PER_TICK;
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
    public static int idleDrainFePerTick(int formedSize) {
        return switch (formedSize) { case 7 -> 5; case 11 -> 10; case 16 -> 20; default -> 0; };
    }
    public static int pressurizeFePerTick(int formedSize) {
        return switch (formedSize) { case 7 -> 20; case 11 -> 40; case 16 -> 80; default -> 0; };
    }
}
