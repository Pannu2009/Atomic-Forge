package com.arzh.atomicforge.machine;
/** ContainerData syncs values as shorts; large FE/mB values are encoded
 *  so they survive sync instead of overflowing. Pure and unit-tested. */
public final class GuiEncoding {
    public static final int COUNT = 20;
    private GuiEncoding() {}
    public static int energyHigh(int fe) { return fe / 1000; }
    public static int energyLow(int fe) { return fe % 1000; }
    public static int decodeEnergy(int high, int low) { return high * 1000 + low; }
    public static int fluid(int mb) { return mb / 10; }
    public static int decodeFluid(int v) { return v * 10; }
    /** Compact fluid text that fits the GUI column (no overflow line). */
    public static String fluidText(int mb, int cap) {
        return mb + "/" + cap + " mB";
    }
    public static String energyText(int fe, int cap) {
        return fe + "/" + cap + " FE";
    }
}
