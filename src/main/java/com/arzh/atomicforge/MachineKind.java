package com.arzh.atomicforge;

public enum MachineKind {
    BOILER(2, 10000, "block.atomicforge.steam_boiler"),
    PIPE(0, 2000, "block.atomicforge.steam_pipe"),
    CONTROLLER(4, 8000, "block.atomicforge.accelerator_controller"),
    CHILLER(3, 0, "block.atomicforge.chiller"),
    WASTE_BIN(9, 0, "block.atomicforge.waste_bin"),
    INPUT_PORT(1, 0, "block.atomicforge.input_port"),
    OUTPUT_PORT(1, 0, "block.atomicforge.output_port");

    public final int slots;
    public final int steamCap;
    public final String titleKey;

    MachineKind(int slots, int steamCap, String titleKey) {
        this.slots = slots;
        this.steamCap = steamCap;
        this.titleKey = titleKey;
    }
}
