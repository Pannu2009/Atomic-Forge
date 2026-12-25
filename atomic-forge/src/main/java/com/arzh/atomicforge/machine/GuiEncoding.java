package com.arzh.atomicforge.machine;
/** ContainerData syncs values as shorts; large FE/mB values are encoded
 *  so they survive sync instead of overflowing. Pure and unit-tested. */
public final class GuiEncoding {
    public static final int COUNT = 48;
    private GuiEncoding() {}
    public static int energyHigh(int fe) { return fe / 1000; }
    public static int energyLow(int fe) { return fe % 1000; }
    public static int decodeEnergy(int high, int low) { return high * 1000 + low; }
    public static int fluid(int mb) { return mb / 10; }
    public static int decodeFluid(int v) { return v * 10; }
    /** Compact fluid text that fits the GUI column (no overflow line). */
    public static String fluidText(int mb, int cap) {
        return compact(mb) + "/" + compact(cap) + " mB";
    }
    public static String energyText(int fe, int cap) {
        return compact(fe) + "/" + compact(cap) + " FE";
    }
    /** 950, 12.5k, 4.0M - short enough for GUI columns. */
    public static String compact(long v) {
        if (v < 1000) return Long.toString(v);
        if (v < 1_000_000) return trim(v / 1000.0) + "k";
        return trim(v / 1_000_000.0) + "M";
    }
    private static String trim(double d) {
        String s = String.format(java.util.Locale.ROOT, "%.1f", d);
        return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s;
    }
}
