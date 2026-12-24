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
            "Allow 8 Gold -> 1 Netherite Scrap on a 16x16 accelerator. "
            + "Off by default; the datapack recipe is also disabled by default.")
            .define("enableNetheriteRecipe", false);
        s.pop(); s.push("thermal");
        ENABLE_COOLING=s.comment("Accelerator heat/coolant/scalding. Off = no heat/coolant.").define("enableCooling",true);
        REDSTONE_PAUSES=s.comment("Redstone signal on controller pauses processing.").define("redstonePauses",true); s.pop(); SERVER_SPEC = s.build();
    }
    private AtomicForgeConfig() {}
}
