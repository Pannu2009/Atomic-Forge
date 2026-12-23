package com.arzh.atomicforge.multiblock;
/** Accelerator component kinds. Ports replace non-corner perimeter coils. */
public enum ComponentKind {
    CONTROLLER(false), COIL(false), FRAME(false),
    ENERGY_PORT(true), ITEM_INPUT_PORT(true), ITEM_OUTPUT_PORT(true),
    FLUID_INPUT_PORT(true), FLUID_OUTPUT_PORT(true);
    private final boolean port;
    ComponentKind(boolean port) { this.port = port; }
    public boolean isPort() { return port; }
}
