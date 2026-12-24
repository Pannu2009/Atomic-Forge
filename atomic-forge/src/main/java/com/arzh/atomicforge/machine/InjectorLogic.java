package com.arzh.atomicforge.machine;
/** Pure Creative Energy Injector rules (unit-tested). */
public final class InjectorLogic {
    public static final int[] RATES = {100, 1000, 5000, 20000, 100000};
    private InjectorLogic() {}
    public static int rate(int index) {
        return RATES[Math.max(0, Math.min(index, RATES.length - 1))];
    }
    public static int nextIndex(int index) {
        return (Math.max(0, index) + 1) % RATES.length;
    }
    /** Generates only when switched on and placed by a creative player.
     *  A survival-placed injector (e.g. given by command) never outputs. */
    public static boolean canGenerate(boolean enabled, boolean creativePlaced) {
        return enabled && creativePlaced;
    }
    /** FE actually pushed this tick: never above rate, never negative. */
    public static int pushAmount(int rate, int acceptedByNeighbours) {
        return Math.max(0, Math.min(rate, acceptedByNeighbours));
    }
}
