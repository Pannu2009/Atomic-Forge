package com.arzh.atomicforge;
import net.neoforged.neoforge.common.ModConfigSpec;
/** Config. Netherite transmutation is a server setting so it syncs to
 *  clients for GUI/JEI and modpack developers control it per world. */
public final class AtomicForgeConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue DEBUG_LOGGING;
    public static final ModConfigSpec SERVER_SPEC;
    public static final ModConfigSpec.BooleanValue ENABLE_NETHERITE_RECIPE;
    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("general");
        DEBUG_LOGGING = b.comment("Extra debug logging for Atomic Forge machines.")
            .define("debugLogging", false);
        b.pop();
        SPEC = b.build();
        ModConfigSpec.Builder s = new ModConfigSpec.Builder();
        s.push("recipes");
        ENABLE_NETHERITE_RECIPE = s.comment(
            "Allow 8 Gold -> 1 Netherite Scrap on a 16x16 accelerator. "
            + "Off by default; the datapack recipe is also disabled by default.")
            .define("enableNetheriteRecipe", false);
        s.pop();
        SERVER_SPEC = s.build();
    }
    private AtomicForgeConfig() {}
}
