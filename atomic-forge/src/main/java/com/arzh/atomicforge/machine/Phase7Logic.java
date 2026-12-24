package com.arzh.atomicforge.machine;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
/**
 * Pure Phase 7 machine decisions and rates (unit-testable, same
 * style as ProcessingLogic). Block entities apply the decisions;
 * nothing here touches the level.
 */
public final class Phase7Logic {
    private Phase7Logic() {}
    /** GUI status line. Ordinal is synced through ContainerData. */
    public enum Status {
        IDLE("Idle"), RUNNING("Running"),
        NO_ENERGY("Paused: No Energy"), NO_INPUT("Paused: No Input"),
        OUTPUT_FULL("Paused: Output Full"), NO_FUEL("Paused: No Fuel"),
        HEATING("Heating Up"), NO_WATER_SOURCE("Paused: No Water Source"),
        MISSING_FLUID("Paused: Fluid Not Registered"),
        MISSING_ITEM("Paused: Output Item Not Registered");
        public final String label;
        Status(String label) { this.label = label; }
        public static Status byCode(int code) {
            Status[] v = values();
            return code >= 0 && code < v.length ? v[code] : IDLE;
        }
    }
    // Chiller: water -> cold_water, batch conversion.
    public static final int CHILLER_FE_PER_TICK = 100;
    public static final int CHILLER_TICKS = 80;      // per 1000 mB
    public static final int CHILLER_MB = 1000;
    public static final int CHILLER_ICE_FE_PER_TICK = 400;
    public static final int CHILLER_ICE_TICKS = 200;
    public static final int COOLANT_7_MB_PER_SEC = 50;
    public static final int COOLANT_11_MB_PER_SEC = 100;
    public static final int COOLANT_16_MB_PER_SEC = 200;
    public static int coolantPerSec(int ring){return ring>=16?200:ring>=11?100:50;}
    public static double boilerHeatFraction(boolean scalding){return scalding?15.0/80.0:1.0;}
    // Cooling tank: cold_water + 1 crushed_ice -> ice_water.
    public static final int COOLING_TICKS = 24;      // per 1000 mB
    public static final int COOLING_MB = 250;
    // Ice crusher: FE + ice block -> crushed_ice items.
    public static final int CRUSHER_FE_PER_TICK = 50;
    public static final int CRUSHER_TICKS = 40;
    // Boiler: fuel heat, water|scalding -> steam (1:1 conversion).
    public static final int BOILER_WATER_MB_PER_TICK = 10;
    public static final int BOILER_SCALDING_MB_PER_TICK = 20;
    public static final int BOILER_STEAM_PER_MB = 1;
    public static final double BOILER_MIN_TEMP_WATER = 100.0;
    public static final double BOILER_MIN_TEMP_SCALDING = 80.0;
    public static final double BOILER_MAX_TEMP = 300.0;
    // Steam pipe: buffer transfer to neighbours.
    public static final int PIPE_MB_PER_TICK = 1000;
    // Water pump: FE + adjacent water source -> tank, then push out.
    public static final int PUMP_FE_PER_TICK = 50;
    public static final int PUMP_MB_PER_TICK = 100;
    public static final int PUMP_PUSH_MB_PER_TICK = 200;
    // Lava heat generator: lava -> FE, waste heat scalds water.
    public static final int LAVA_FE_PER_TICK = 100;
    public static final int LAVA_MB_PER_CYCLE = 1;    // every N ticks
    public static final int LAVA_TICKS_PER_MB = 2;    // = 120 FE/mB
    public static final int LAVA_PUSH_FE_PER_TICK = 500;
    public static final int SCALD_MB_PER_TICK = 10;
    public static final int TURBINE_MB_PER_TICK=50;
    public static final int TURBINE_FE_PER_MB=20;
    public static final int TURBINE_PUSH_FE_PER_TICK=1000;
    /** Crushed ice yield, or 0 if the stack is not crushable. */
    public static int crushYield(ItemStack stack) {
        if (stack.is(Items.ICE)) return 24;
        if (stack.is(Items.PACKED_ICE)) return 48;
        if (stack.is(Items.BLUE_ICE)) return 64;
        return 0;
    }
    /** Furnace burn time in ticks, 0 if not fuel. */
    public static int fuelTicks(ItemStack stack) {
        return stack.isEmpty() ? 0
            : stack.getBurnTime(RecipeType.SMELTING);
    }
    /** Input-slot validity per kind (menu + item capability share it). */
    public static boolean validInput(MachineKind kind, ItemStack stack) {
        return switch (kind) {
            case ICE_CRUSHER -> crushYield(stack) > 0;
            case BOILER -> fuelTicks(stack) > 0;
            case COOLING_TANK -> Phase7Fluids.crushedIce() != null
                && stack.is(Phase7Fluids.crushedIce());
            default -> false;
        };
    }
    /** Batch gate shared by chiller / cooling tank / crusher. */
    public static Status batchGate(boolean inputReady, boolean energyReady,
            boolean outputFits) {
        if (!inputReady) return Status.NO_INPUT;
        if (!outputFits) return Status.OUTPUT_FULL;
        if (!energyReady) return Status.NO_ENERGY;
        return Status.RUNNING;
    }
}
