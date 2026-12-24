package com.arzh.atomicforge.machine;
/** Pure processing decisions (unit-tested); controller applies them. */
public final class ProcessingLogic {
    public enum Decision { RUN, PAUSE_ENERGY, PAUSE_OUTPUT, COMPLETE, INVALID }
    public enum Detail {
        IDLE("Idle"), READY("Ready"), PROCESSING("Processing"),
        PAUSED_ENERGY("Paused: Insufficient Energy"),
        PAUSED_OUTPUT("Paused: Output Full"),
        INVALID("Invalid Structure");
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
    /** Energy after one running tick; never negative, no duplication. */
    public static int energyAfterTick(int stored, int perTick) {
        return stored < perTick ? stored : stored - perTick;
    }
}
