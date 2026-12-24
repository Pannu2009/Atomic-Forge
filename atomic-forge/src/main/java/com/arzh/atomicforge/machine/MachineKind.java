package com.arzh.atomicforge.machine;
/**
 * Phase 7 single-block machines: one config row per machine so the
 * generic block / block entity / menu / screen stay shared.
 * Tank roles per kind (tankIn / tankAux / tankOut):
 *   CHILLER            water      / -     / cold_water
 *   COOLING_TANK       cold_water / -     / ice_water   (+ crushed_ice slot)
 *   ICE_CRUSHER        -          / -     / -           (ice -> crushed_ice)
 *   BOILER             water|scalding / - / steam     (+ fuel slot)
 *   STEAM_PIPE         any (buffer, both ways) / - / -
 *   WATER_PUMP         water (storage, drain-only) / - / -
 *   LAVA_HEAT_GENERATOR lava      / water / scalding_water (+ FE out)
 * A capacity of 0 means "no such tank / no energy buffer".
 * All numbers are draft balance, meant to move to config later.
 */
public enum MachineKind {
    CHILLER("chiller", 100_000, 2_000, 0, 8_000, 0, 8_000, false, false),
    COOLING_TANK("cooling_tank", 0, 0, 0, 16_000, 0, 16_000, true, false),
    ICE_CRUSHER("ice_crusher", 50_000, 1_000, 0, 0, 0, 0, true, true),
    BOILER("boiler", 0, 0, 0, 16_000, 0, 64_000, true, false),
    STEAM_TURBINE("steam_turbine", 200_000, 0, 2_000, 16_000, 0, 16_000, false, false),
    STEAM_PIPE("steam_pipe", 0, 0, 0, 1_000, 0, 0, false, false),
    WATER_PUMP("water_pump", 50_000, 1_000, 0, 8_000, 0, 0, false, false),
    LAVA_HEAT_GENERATOR("lava_heat_generator",
        200_000, 0, 2_000, 8_000, 8_000, 8_000, false, false);
    public final String id;
    public final int energyCap, maxReceive, maxExtract;
    public final int tankInCap, tankAuxCap, tankOutCap;
    public final boolean hasInputSlot, hasOutputSlot;
    MachineKind(String id, int energyCap, int maxReceive, int maxExtract,
            int tankInCap, int tankAuxCap, int tankOutCap,
            boolean hasInputSlot, boolean hasOutputSlot) {
        this.id = id;
        this.energyCap = energyCap;
        this.maxReceive = maxReceive;
        this.maxExtract = maxExtract;
        this.tankInCap = tankInCap;
        this.tankAuxCap = tankAuxCap;
        this.tankOutCap = tankOutCap;
        this.hasInputSlot = hasInputSlot;
        this.hasOutputSlot = hasOutputSlot;
    }
    public String langKey() { return "block.atomicforge." + id; }
    public boolean hasEnergy() { return energyCap > 0; }
}
