package com.arzh.atomicforge.machine;
/** Pure processing decisions (unit-tested); controller applies them. */
public final class ProcessingLogic {
    public enum Decision { RUN, PAUSE_ENERGY, PAUSE_OUTPUT, COMPLETE, INVALID }
    public enum Detail {
        IDLE("Idle"), READY("Ready"), PROCESSING("Processing"),
        PAUSED_ENERGY("Paused: Insufficient Energy"),
        PAUSED_OUTPUT("Paused: Output Full"),
        INVALID("Invalid Structure"),
        RING_TOO_SMALL("Unavailable: Ring Too Narrow"),
        NEED_COILS("Unavailable: Not Enough Coils"),
        VALIDATING("Validating Structure"),
        PAUSED_OVERHEAT("Paused: Overheated - Needs Coolant"),
        PAUSED_SCALDING("Paused: Scalding Output Full"),
        PRESSURIZING("Pressurizing");
        public final String label;
        Detail(String label) { this.label = label; }
        public static Detail byCode(int code) {
            Detail[] v = values();
            return code >= 0 && code < v.length ? v[code] : IDLE;
        }
    }
    private ProcessingLogic() {}
    public static Decision decide(boolean formed, int progressTicks,
            int durationTicks, int energyStored, int energyPerTick,
            boolean outputFits) {
        if (!formed) return Decision.INVALID;
        if (progressTicks >= durationTicks)
            return outputFits ? Decision.COMPLETE : Decision.PAUSE_OUTPUT;
        if (energyStored < energyPerTick) return Decision.PAUSE_ENERGY;
        return Decision.RUN;
    }
    public static Detail detail(Decision d, boolean ingredientsReady) {
        return switch (d) {
            case RUN -> Detail.PROCESSING;
            case PAUSE_ENERGY -> Detail.PAUSED_ENERGY;
            case PAUSE_OUTPUT -> Detail.PAUSED_OUTPUT;
            case INVALID -> Detail.INVALID;
            case COMPLETE -> Detail.READY;
        };
    }
    /** Pure output-fit check across output slots. */
    public static boolean outputFits(String[] slotItems, int[] slotCounts,
            int slotLimit, String outItem, int outCount) {
        int remaining = outCount;
        for (int i = 0; i < slotItems.length; i++) {
            if (slotItems[i] == null || slotItems[i].isEmpty())
                remaining -= Math.min(remaining, slotLimit);
            else if (slotItems[i].equals(outItem))
                remaining -= Math.min(remaining, slotLimit - slotCounts[i]);
            if (remaining <= 0) return true;
        }
        return remaining <= 0;
    }
    /** Larger rings run smaller-ring recipes; smaller never runs higher. */
    public static boolean ringAllows(int formedSize, int minRing) {
        return formedSize >= minRing && minRing > 0;
    }
    /** Free-size gates: width and coils are separate requirements. */
    public static boolean recipeAllows(int width, int coils, int minWidth, int minCoils) {
        return com.arzh.atomicforge.multiblock.FreeSizeLogic.gatesMet(width, coils, minWidth, minCoils);
    }
    public static double coilSpeed(int coils, int baseCoils) {
        return com.arzh.atomicforge.multiblock.FreeSizeLogic.speed(coils, baseCoils);
    }
    public static int energyPerTickAtSpeed(int baseEnergyPerTick, double speed) {
        return com.arzh.atomicforge.multiblock.FreeSizeLogic.energyPerTick(baseEnergyPerTick, speed);
    }
    public static int coolantRateAtSpeed(int baseRateMbPerSec, double speed) {
        return com.arzh.atomicforge.multiblock.FreeSizeLogic.coolantRateMbPerSec(baseRateMbPerSec, speed);
    }
    /** Energy after one running tick; never negative, no duplication. */
    public static int energyAfterTick(int stored, int perTick) {
        return stored < perTick ? stored : stored - perTick;
    }

    // ---- Speed / cost scaling ----
    // Bigger rings advance progress faster, so every per-tick cost
    // rate scales with the same tier speed: running faster must never
    // make the recipe total cheaper. Steam, coolant and FE totals
    // stay fixed; only the running time shrinks.

    /** Progress multiplier from the formed ring tier alone. */
    public static double tierSpeed(int formedSize) {
        return switch (formedSize) {
            case 11 -> 1.5;
            case 16 -> 2.5;
            default -> 1.0; // 7x7 (and unformed display fallback)
        };
    }

    /** Nominal progress per tick before the temperature slowdown. */
    public static double speedMultiplier(int formedSize) {
        return tierSpeed(formedSize);
    }

    /**
     * FE/t for a recipe at this tier. Scales with the tier speed, so
     * the FE total over the shortened run is unchanged by tier.
     * Temperature slowdown is deliberately not in here: a hot, dry
     * machine still pays full FE/t while progressing slower, as before.
     */
    public static int energyPerTick(int baseEnergyPerTick, int formedSize) {
        return Math.max(1, (int) Math.round(baseEnergyPerTick
            * speedMultiplier(formedSize)));
    }

    /**
     * Coolant drain rate (mB/s) at this tier: the ring's base rate
     * scaled by the tier speed. Over the shortened run the coolant
     * (and 1:1 scalding) total stays fixed instead of dropping with
     * speed.
     */
    public static int coolantRateMbPerSec(int baseRateMbPerSec, int formedSize) {
        if (baseRateMbPerSec <= 0) return 0;
        return Math.max(1, (int) Math.round(baseRateMbPerSec
            * speedMultiplier(formedSize)));
    }

    // ---- Steam ledger (1.0.4 trickle fix) ----
    // Pressure is steam only: 100 mB = 1 bar, recipe pressure is fixed
    // at 20..100 bar, so a recipe's fixed steam total is
    // pressure * 100 mB. Each tick's share is that total times the
    // fraction of progress the tick will advance (speed included), and
    // the share must be paid in full from the tank BEFORE progress
    // advances. A trickle therefore pauses the machine instead of
    // carrying it to completion, and any debt (e.g. migrated from a
    // pre-1.0.4 save) must be settled before further progress or
    // completion. Balance is prepaid credit minus debt, in mB; the
    // fractional part carries ceil() rounding between ticks so the
    // drained total over a full recipe is exactly the fixed total.

    public static final int STEAM_MB_PER_BAR = 100;
    public static final double MIN_PRESSURE_BAR = 20.0;
    public static final double MAX_PRESSURE_BAR = 100.0;

    /** Recipe pressure clamped to the fixed 20..100 bar range. */
    public static double clampPressureBar(double pressureBar) {
        if (!Double.isFinite(pressureBar)) return MIN_PRESSURE_BAR;
        return Math.max(MIN_PRESSURE_BAR, Math.min(MAX_PRESSURE_BAR, pressureBar));
    }

    /** Fixed steam total (mB) a recipe must consume, start to finish. */
    public static int steamTotalMb(double pressureBar) {
        return (int) Math.round(clampPressureBar(pressureBar) * STEAM_MB_PER_BAR);
    }

    /** Steam share (mB, fractional) for advancing {@code advanceTicks}
     *  of progress in a recipe of {@code durationTicks}. */
    public static double steamShareMb(double pressureBar, double advanceTicks,
            int durationTicks) {
        if (durationTicks <= 0 || advanceTicks <= 0) return 0.0;
        return steamTotalMb(pressureBar) * advanceTicks / durationTicks;
    }

    /**
     * One tick's steam payment. {@code canRun} is false when the tank
     * cannot cover debt + this tick's share: the caller pauses and
     * drains nothing, so trickled steam accumulates in the tank until
     * it can cover a tick. When it can cover, {@code drainMb} is the
     * whole-mB amount to drain before advancing progress.
     */
    public record SteamPlan(boolean canRun, int drainMb, double newBalanceMb) {}
    public static SteamPlan planSteam(double balanceMb, double shareMb, int tankMb) {
        double owedMb = shareMb - balanceMb;
        if (owedMb <= 1e-6)
            return new SteamPlan(true, 0, balanceMb - shareMb);
        int drainMb = (int) Math.ceil(owedMb - 1e-6);
        if (tankMb < drainMb)
            return new SteamPlan(false, 0, balanceMb);
        return new SteamPlan(true, drainMb, balanceMb + drainMb - shareMb);
    }
}
