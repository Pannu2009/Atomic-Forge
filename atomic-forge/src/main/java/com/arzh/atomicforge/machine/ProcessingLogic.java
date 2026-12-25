package com.arzh.atomicforge.machine;
/** Pure processing decisions (unit-tested); controller applies them. */
public final class ProcessingLogic {
    public enum Decision { RUN, PAUSE_ENERGY, PAUSE_OUTPUT, COMPLETE, INVALID }
    public enum Detail {
        IDLE("Idle"), READY("Ready"), PROCESSING("Processing"),
        PAUSED_ENERGY("Paused: Insufficient Energy"),
        PAUSED_OUTPUT("Paused: Output Full"),
        INVALID("Invalid Structure"),
        RING_TOO_SMALL("Unavailable: Ring Too Small"),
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
    /** Energy after one running tick; never negative, no duplication. */
    public static int energyAfterTick(int stored, int perTick) {
        return stored < perTick ? stored : stored - perTick;
    }

    // ---- Speed / cost scaling (1.0.4) ----
    // Bigger rings and speed upgrades advance progress faster, so every
    // per-tick cost rate scales with the same speed: running faster
    // must never make the recipe total cheaper. Steam and coolant
    // totals stay fixed; FE total is fixed for tier speed and slightly
    // higher with speed upgrades (5% per level on top of the speed).

    /** Progress multiplier from the formed ring tier alone. */
    public static double tierSpeed(int formedSize) {
        return switch (formedSize) {
            case 11 -> 1.5;
            case 16 -> 2.5;
            default -> 1.0; // 7x7 (and unformed display fallback)
        };
    }

    /** Progress multiplier from speed upgrades alone (max level 3). */
    public static double upgradeSpeed(int speedUpgrades) {
        return 1.0 + 0.25 * Math.max(0, Math.min(3, speedUpgrades));
    }

    /** Nominal progress per tick before the temperature slowdown. */
    public static double speedMultiplier(int formedSize, int speedUpgrades) {
        return tierSpeed(formedSize) * upgradeSpeed(speedUpgrades);
    }

    /**
     * FE/t for a recipe at this tier/upgrade state. Scales with the
     * full speed multiplier (so the FE total over the shortened run
     * is unchanged by tier, and slightly higher with speed upgrades),
     * then the efficiency discount applies. Temperature slowdown is
     * deliberately not in here: a hot, dry machine still pays full
     * FE/t while progressing slower, as before.
     */
    public static int energyPerTick(int baseEnergyPerTick, int formedSize,
            int speedUpgrades, int efficiencyUpgrades) {
        double surcharge = 1.0 + 0.05 * Math.max(0, Math.min(3, speedUpgrades));
        double efficiency = 1.0 - 0.15 * Math.max(0, Math.min(3, efficiencyUpgrades));
        return Math.max(1, (int) Math.round(baseEnergyPerTick
            * speedMultiplier(formedSize, speedUpgrades) * surcharge * efficiency));
    }

    /**
     * Coolant drain rate (mB/s) at this tier/upgrade state: the ring's
     * base rate scaled by the full speed multiplier, then the coolant
     * upgrade discount. Over the shortened run the coolant (and 1:1
     * scalding) total stays fixed instead of dropping with speed.
     */
    public static int coolantRateMbPerSec(int baseRateMbPerSec, int formedSize,
            int speedUpgrades, int coolantUpgrades) {
        if (baseRateMbPerSec <= 0) return 0;
        double discount = 1.0 - 0.2 * Math.max(0, Math.min(3, coolantUpgrades));
        return Math.max(1, (int) Math.round(baseRateMbPerSec
            * speedMultiplier(formedSize, speedUpgrades) * discount));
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
