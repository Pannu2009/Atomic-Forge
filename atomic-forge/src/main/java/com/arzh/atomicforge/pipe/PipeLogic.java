package com.arzh.atomicforge.pipe;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.function.ToIntFunction;

/** Pure decisions (no Minecraft types), so they can be unit tested. */
public final class PipeLogic {
    public enum Resource { ITEM, FLUID, ENERGY }

    public enum Kind {
        ITEM, FLUID, ENERGY, UNIVERSAL;
        public boolean carries(Resource r) {
            return this == UNIVERSAL || name().equals(r.name());
        }
        /** Same family, or either end is universal. */
        public boolean joins(Kind other) {
            return this == other || this == UNIVERSAL || other == UNIVERSAL;
        }
    }

    public enum Redstone {
        IGNORE("Ignore redstone"), POWERED("Run when powered"), UNPOWERED("Run when unpowered");
        public final String label;
        Redstone(String label) { this.label = label; }
        public boolean allows(boolean powered) {
            return this == IGNORE || (this == POWERED) == powered;
        }
    }

    public enum Distribution {
        ROUND_ROBIN("Round robin"), NEAREST("Nearest first"),
        FURTHEST("Furthest first"), RANDOM("Random");
        public final String label;
        Distribution(String label) { this.label = label; }
    }

    /** Destinations in the order they should be tried this operation. */
    public static <T> List<T> order(List<T> targets, ToIntFunction<T> distance,
            Distribution mode, int turn, Random random) {
        List<T> out = new ArrayList<>(targets);
        switch (mode) {
            case NEAREST -> out.sort(Comparator.comparingInt(distance));
            case FURTHEST -> out.sort(Comparator.comparingInt(distance).reversed());
            case RANDOM -> Collections.shuffle(out, random);
            case ROUND_ROBIN -> {
                if (!out.isEmpty()) Collections.rotate(out, -Math.floorMod(turn, out.size()));
            }
        }
        return out;
    }

    private PipeLogic() {}
}
