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
}
