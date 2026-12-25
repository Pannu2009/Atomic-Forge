package com.arzh.atomicforge.pipe;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;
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

    /**
     * Filter check. An empty filter (no non-blank entries) passes
     * everything in both modes, so a fresh side is never blocked.
     * Matching is by registry id only; item components and fluid
     * components are ignored.
     */
    public static boolean filterAllows(List<String> entries, boolean whitelist, String id) {
        boolean any = false;
        for (String e : entries) {
            if (e == null || e.isEmpty()) continue;
            any = true;
            if (e.equals(id)) return whitelist;
        }
        return !any || !whitelist;
    }

    /** A handler must never report accepting more than it was given. */
    public static int clampAccepted(int accepted, int offered) {
        return Math.max(0, Math.min(accepted, Math.max(0, offered)));
    }

    /**
     * Destinations in try-order. ROUND_ROBIN starts just after the
     * last destination actually served (by stable key), not after a
     * raw counter: a counter skips or repeats destinations whenever
     * the target list changes size or one operation serves several
     * destinations. If the last-served key is gone, start at the
     * front. Other modes ignore the key. Ties in distance break by
     * key so the order is deterministic.
     */
    public static <T> List<T> orderAfter(List<T> targets, ToIntFunction<T> distance,
            Function<T, String> key, Distribution mode, String lastServed, Random random) {
        List<T> out = new ArrayList<>(targets);
        switch (mode) {
            case NEAREST -> out.sort(Comparator.comparingInt(distance)
                .thenComparing(key));
            case FURTHEST -> out.sort(Comparator.comparingInt(distance).reversed()
                .thenComparing(key));
            case RANDOM -> Collections.shuffle(out, random);
            case ROUND_ROBIN -> {
                out.sort(Comparator.comparing(key));
                if (lastServed != null && out.size() > 1) {
                    for (int i = 0; i < out.size(); i++) {
                        if (key.apply(out.get(i)).equals(lastServed)) {
                            Collections.rotate(out, -(i + 1));
                            break;
                        }
                    }
                }
            }
        }
        return out;
    }

    /** BlockPos.asLong packing: x in bits 38..63, z in 12..37, y in 0..11. */
    public static boolean packedAdjacentOrEqual(long a, long b) {
        int dx = Math.abs((int) (a >> 38) - (int) (b >> 38));
        int dz = Math.abs((int) (a << 26 >> 38) - (int) (b << 26 >> 38));
        int dy = Math.abs((int) (a << 52 >> 52) - (int) (b << 52 >> 52));
        return dx + dy + dz <= 1;
    }

    /**
     * Scoped change log for pipe-network cache invalidation. Each
     * change records only the dimension and position that changed;
     * a cached network is stale only when a later change is at or
     * next to a position in its footprint (its pipes, its machine
     * targets and its frontier), never because a pipe changed
     * somewhere else in the world. Old entries are pruned; a cache
     * older than the retained window is treated as stale.
     */
    public static final class ChangeLog {
        private record Entry(long seq, String dimension, long packedPos) {}
        private static final int MAX_ENTRIES = 8192;
        private final Deque<Entry> entries = new ArrayDeque<>();
        private long seq;

        public synchronized long currentSeq() { return seq; }

        public synchronized void record(String dimension, long packedPos) {
            entries.addLast(new Entry(++seq, dimension, packedPos));
            while (entries.size() > MAX_ENTRIES) entries.removeFirst();
        }

        /** True when a change after {@code sinceSeq} touches the footprint. */
        public synchronized boolean affects(String dimension, Set<Long> footprint,
                long sinceSeq) {
            if (sinceSeq >= seq) return false;
            Entry oldest = entries.peekFirst();
            if (oldest == null || sinceSeq < oldest.seq() - 1) return true;
            for (Entry e : entries) {
                if (e.seq() <= sinceSeq || !e.dimension().equals(dimension)) continue;
                for (long pos : footprint)
                    if (packedAdjacentOrEqual(pos, e.packedPos())) return true;
            }
            return false;
        }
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
