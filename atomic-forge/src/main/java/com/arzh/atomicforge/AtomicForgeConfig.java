package com.arzh.atomicforge;
import net.neoforged.neoforge.common.ModConfigSpec;
/** Common config. Accelerator tuning values land here in later phases. */
public final class AtomicForgeConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue DEBUG_LOGGING;
    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("general");
        DEBUG_LOGGING = b.comment("Extra debug logging for Atomic Forge machines.")
            .define("debugLogging", false);
        b.pop();
        SPEC = b.build();
    }
    private AtomicForgeConfig() {}
}
