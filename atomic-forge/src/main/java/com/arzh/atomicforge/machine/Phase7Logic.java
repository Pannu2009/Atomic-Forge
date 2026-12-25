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
    /**
     * Heat removed per mB boiled, relative to water (= 1.0).
     * Scalding water removes 0.25x as much heat per mB; it boils
     * at twice the mB/t, so its per-tick cooling is 0.5x water's
     * (see boilerCoolPerTick). This is the single source for that
     * ratio: BoilerBlockEntity derives its cooling from here.
     */
    public static final double BOILER_SCALDING_HEAT_FRACTION = 0.25;
    public static double boilerHeatFraction(boolean scalding) {
        return scalding ? BOILER_SCALDING_HEAT_FRACTION : 1.0;
    }
    // Cooling tank: 250 mB water->cold or cold->ice per crushed ice.
    public static final int COOLING_TICKS = 24;      // per 250 mB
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
    /** Temperature removed per tick while boiling water. */
    public static final double BOILER_WATER_COOL_PER_TICK = 0.5;
    /**
     * Temperature removed per tick while boiling: water 0.5 C/t
     * (10 mB/t), scalding 0.25 C/t (20 mB/t at 0.25x heat per mB).
     * Derived from the mB rates and boilerHeatFraction so the
     * helper, the constants and the boiler can never disagree.
     */
    public static double boilerCoolPerTick(boolean scalding) {
        int mbPerTick = scalding ? BOILER_SCALDING_MB_PER_TICK
            : BOILER_WATER_MB_PER_TICK;
        return BOILER_WATER_COOL_PER_TICK * boilerHeatFraction(scalding)
            * mbPerTick / BOILER_WATER_MB_PER_TICK;
    }
    // Steam pipe: buffer transfer to neighbours.
    // Water pump: FE + adjacent water source -> tank, then push out.
    public static final int PUMP_FE_PER_TICK = 50;
    public static final int PUMP_MB_PER_TICK = 100;
    public static final int PUMP_PUSH_MB_PER_TICK = 200;
    // Lava heat generator, two stacking modes (waste heat scalds
    // water in either):
    //  - Tank mode: burns tank lava at 100 FE/t, 1 mB per 2 ticks
    //    = 200 FE/mB, so one bucket is 200,000 FE over 100 s.
    //  - Passive mode: each adjacent lava SOURCE block (any of the
    //    6 sides, flowing lava does not count) adds 10 FE/t and is
    //    never consumed, so 1-6 sides give 10-60 FE/t for free.
    // Both together: 110-160 FE/t. The GUI rate line shows the
    // current total (passive + tank when tank lava is present).
    public static final int LAVA_FE_PER_TICK = 100;
    public static final int LAVA_MB_PER_CYCLE = 1;    // every N ticks
    public static final int LAVA_TICKS_PER_MB = 2;    // = 200 FE/mB
    public static final int LAVA_PASSIVE_FE_PER_TICK_PER_SIDE = 10;
    public static final int LAVA_PUSH_FE_PER_TICK = 500;
    /** Passive FE/t for a count of adjacent lava source sides. */
    public static int lavaPassiveFePerTick(int lavaSourceSides) {
        return Math.max(0, Math.min(6, lavaSourceSides))
            * LAVA_PASSIVE_FE_PER_TICK_PER_SIDE;
    }
    /** Total FE/t: passive sides plus tank mode when it has lava. */
    public static int lavaFePerTick(int lavaSourceSides,
            boolean tankMode) {
        return lavaPassiveFePerTick(lavaSourceSides)
            + (tankMode ? LAVA_FE_PER_TICK : 0);
    }
    public static final int SCALD_MB_PER_TICK = 10;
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
