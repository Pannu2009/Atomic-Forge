package com.arzh.atomicforge.pipe;

/** Upgrade installed on an extracting side. Defaults are editable in the server config. */
public enum PipeTier {
    //      items, fluid mB, FE per tick, ticks between item/fluid moves
    NONE(      4,     500,        512, 20),
    BASIC(     8,    1000,       2048, 15),
    IMPROVED( 16,    4000,       8192, 10),
    ADVANCED( 32,    8000,      32768,  5),
    ULTIMATE( 64,   32000,     131072,  2),
    INFINITY(256,  256000,    2000000,  1);

    final int defaultItems, defaultFluid, defaultEnergy, defaultInterval;

    PipeTier(int items, int fluid, int energy, int interval) {
        defaultItems = items;
        defaultFluid = fluid;
        defaultEnergy = energy;
        defaultInterval = interval;
    }
    public boolean redstoneControl() { return ordinal() >= BASIC.ordinal(); }
    public boolean distributionControl() { return ordinal() >= IMPROVED.ordinal(); }
}
