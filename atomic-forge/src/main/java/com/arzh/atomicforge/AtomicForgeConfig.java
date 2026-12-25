package com.arzh.atomicforge;
import net.neoforged.neoforge.common.ModConfigSpec;
/** Config. Netherite transmutation is a server setting so it syncs to
 *  clients for GUI/JEI and modpack developers control it per world. */
public final class AtomicForgeConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue DEBUG_LOGGING;
    public static final ModConfigSpec.BooleanValue FORMED_PARTICLES_ENABLED;
    public static final ModConfigSpec.IntValue FORMED_PARTICLE_DURATION_TICKS;
    public static final ModConfigSpec.IntValue FORMED_PARTICLE_INTERVAL_TICKS;
    public static final ModConfigSpec.IntValue FORMED_PARTICLE_POSITIONS_PER_BURST;
    public static final ModConfigSpec.IntValue FORMED_PARTICLES_PER_POSITION;
    public static final ModConfigSpec SERVER_SPEC;
    public static final ModConfigSpec.BooleanValue ENABLE_NETHERITE_RECIPE;
    public static final ModConfigSpec.BooleanValue ENABLE_COOLING;
    public static final ModConfigSpec.BooleanValue ENABLE_SOUNDS;
    public static final ModConfigSpec.BooleanValue REDSTONE_PAUSES;
    public static final ModConfigSpec.IntValue FREE_MIN_WIDTH;
    public static final ModConfigSpec.IntValue FREE_MAX_WIDTH;
    public static final ModConfigSpec.IntValue FREE_MIN_HEIGHT;
    public static final ModConfigSpec.IntValue FREE_MAX_HEIGHT;
    public static final ModConfigSpec.IntValue FREE_MIN_COILS;
    public static final ModConfigSpec.IntValue FREE_BASE_COILS;
    public static final ModConfigSpec.IntValue FREE_COOLANT_BASE_MB_PER_SEC;
    public static final ModConfigSpec.IntValue VALIDATION_CELLS_PER_TICK;
    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("general");
        DEBUG_LOGGING = b.comment("Extra debug logging for Atomic Forge machines.")
            .define("debugLogging", false);
        b.pop(); b.push("particles");
        FORMED_PARTICLES_ENABLED=b.define("formedParticlesEnabled",true);
        FORMED_PARTICLE_DURATION_TICKS=b.defineInRange("formedParticleDurationTicks",30,0,200);
        FORMED_PARTICLE_INTERVAL_TICKS=b.defineInRange("formedParticleIntervalTicks",3,1,20);
        FORMED_PARTICLE_POSITIONS_PER_BURST=b.defineInRange("formedParticlePositionsPerBurst",64,1,512);
        FORMED_PARTICLES_PER_POSITION=b.defineInRange("formedParticlesPerPosition",2,1,16);
        ENABLE_SOUNDS=b.define("enableSounds",true); b.pop(); SPEC = b.build();
        ModConfigSpec.Builder s = new ModConfigSpec.Builder();
        s.push("recipes");
        ENABLE_NETHERITE_RECIPE = s.comment(
            "Allow 8 Gold -> 1 Netherite Scrap on a 16+ wide accelerator with 100+ coils. "
            + "Off by default; the datapack recipe is also disabled by default.")
            .define("enableNetheriteRecipe", false);
        s.pop(); s.push("thermal");
        ENABLE_COOLING=s.comment("Accelerator heat/coolant/scalding. Off = no heat/coolant.").define("enableCooling",true);
        REDSTONE_PAUSES=s.comment("Redstone signal on controller pauses processing.").define("redstonePauses",true); s.pop();
        s.push("freeSize");
        FREE_MIN_WIDTH=s.comment("Minimum accelerator width (square footprint).").defineInRange("minWidth",7,7,128);
        FREE_MAX_WIDTH=s.comment("Maximum accelerator width. Default 64; raise toward 128 only after performance testing. Values below minWidth are clamped up in code.").defineInRange("maxWidth",64,7,128);
        FREE_MIN_HEIGHT=s.comment("Minimum accelerator height.").defineInRange("minHeight",5,5,32);
        FREE_MAX_HEIGHT=s.comment("Maximum accelerator height. Values below minHeight are clamped up in code.").defineInRange("maxHeight",32,5,32);
        FREE_MIN_COILS=s.comment("Minimum accelerator coils to form. Empty frame boxes never form. Default 12 so classic 7x7 builds with ports still form; recipe coil gates are separate.").defineInRange("minCoils",12,1,20000);
        FREE_BASE_COILS=s.comment("Coil count at speed 1x. Speed = sqrt(coils/baseCoils), minimum 1x.").defineInRange("baseCoils",19,1,20000);
        FREE_COOLANT_BASE_MB_PER_SEC=s.comment("Coolant drain at speed 1x, mB/s. Actual rate = base * speed.").defineInRange("coolantBaseMbPerSec",50,1,100000);
        VALIDATION_CELLS_PER_TICK=s.comment("Max structure cells checked per tick during incremental validation.").defineInRange("validationCellsPerTick",8192,256,65536);
        s.pop(); SERVER_SPEC = s.build();
    }
    private AtomicForgeConfig() {}
}
