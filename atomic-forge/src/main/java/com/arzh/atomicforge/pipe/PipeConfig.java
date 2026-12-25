package com.arzh.atomicforge.pipe;

import java.util.EnumMap;
import net.neoforged.neoforge.common.ModConfigSpec;

/** config file: atomicforge-pipes-server.toml */
public final class PipeConfig {
    public record Rates(ModConfigSpec.IntValue items, ModConfigSpec.IntValue fluid,
            ModConfigSpec.IntValue energy, ModConfigSpec.IntValue interval) {}

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue MAX_PIPES;
    private static final EnumMap<PipeTier, Rates> RATES = new EnumMap<>(PipeTier.class);

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        MAX_PIPES = b.comment("Largest network one extracting side will search.")
            .defineInRange("maxPipesPerNetwork", 2048, 16, 65536);
        for (PipeTier t : PipeTier.values()) {
            b.push(t.name().toLowerCase(java.util.Locale.ROOT));
            RATES.put(t, new Rates(
                b.defineInRange("itemsPerMove", t.defaultItems, 1, 4096),
                b.defineInRange("fluidPerMove", t.defaultFluid, 1, 10_000_000),
                b.defineInRange("energyPerTick", t.defaultEnergy, 1, Integer.MAX_VALUE),
                b.defineInRange("ticksBetweenMoves", t.defaultInterval, 1, 1200)));
            b.pop();
        }
        SPEC = b.build();
    }

    static Rates rates(PipeTier t) { return RATES.get(t); }
    private PipeConfig() {}
}
