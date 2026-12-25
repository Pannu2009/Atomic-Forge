package com.arzh.atomicforge.pipe;

import com.arzh.atomicforge.pipe.PipeLogic.Resource;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Finds the machines a network can insert into. Never loads chunks. */
final class PipeNetwork {
    /** A machine face reachable through the pipes. */
    record Target(BlockPos pos, Direction face, int distance) {
        /** Stable identity for round-robin, across cache rebuilds. */
        String key() { return pos.asLong() + ":" + face.ordinal(); }
    }

    /**
     * Search result plus its footprint: every pipe visited, every
     * target found and every frontier position (unloaded, wrong-kind
     * or over-limit neighbours). A later change at or next to the
     * footprint is exactly what can change this result, so cache
     * invalidation is scoped to it instead of global.
     *
     * <p>{@code route} is the visited pipe path itself and
     * {@code unloaded} the frontier positions that were in unloaded
     * chunks when the search ran. Chunk unload/load records no block
     * change, so {@link #chunkStateChanged} compares both sets
     * against the live chunk state before a cached result is reused:
     * a route segment that has since unloaded (audit item 9) or a
     * frontier chunk that has since loaded both force a rebuild
     * instead of transferring through, or missing, that chunk.
     */
    record Search(List<Target> targets, Set<Long> footprint,
            Set<Long> route, Set<Long> unloaded) {}

    private static final PipeLogic.ChangeLog CHANGES = new PipeLogic.ChangeLog();

    /** Record one changed pipe position (server side only). */
    static void changed(Level level, BlockPos pos) {
        if (!level.isClientSide)
            CHANGES.record(level.dimension().location().toString(), pos.asLong());
    }

    static long seq() { return CHANGES.currentSeq(); }

    static boolean stale(Level level, Search search, long sinceSeq) {
        return CHANGES.affects(level.dimension().location().toString(),
            search.footprint(), sinceSeq);
    }

    /**
     * True when chunk loading no longer matches the cached search:
     * any pipe on the visited route is now in an unloaded chunk, or
     * any frontier position that was unloaded has since loaded.
     * Checking {@code isLoaded} never loads a chunk. The route is
     * bounded by the pipe limit, so this stays cheap per move.
     */
    static boolean chunkStateChanged(Level level, Search search) {
        for (long packed : search.route())
            if (!level.isLoaded(BlockPos.of(packed))) return true;
        for (long packed : search.unloaded())
            if (level.isLoaded(BlockPos.of(packed))) return true;
        return false;
    }

    static Search find(Level level, BlockPos start, Resource resource) {
        Map<String, Target> targets = new HashMap<>();
        Set<Long> footprint = new HashSet<>();
        Set<Long> route = new HashSet<>();
        Set<Long> unloaded = new HashSet<>();
        Map<BlockPos, Integer> seen = new HashMap<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        seen.put(start, 0);
        queue.add(start);
        footprint.add(start.asLong());
        route.add(start.asLong());
        int limit = PipeConfig.MAX_PIPES.get();
        while (!queue.isEmpty()) {
            BlockPos pos = queue.poll();
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof PipeBlock)) continue;
            int distance = seen.get(pos);
            for (Direction d : Direction.values()) {
                if (state.getValue(PipeBlock.SIDES.get(d)) != PipeSide.LINK) continue;
                BlockPos next = pos.relative(d);
                footprint.add(next.asLong());
                if (!level.isLoaded(next)) {
                    unloaded.add(next.asLong());
                    continue;
                }
                BlockState other = level.getBlockState(next);
                if (other.getBlock() instanceof PipeBlock pipe) {
                    // Transit needs LINK on both ends of the joint. A
                    // neighbour face set to EXTRACT or OFF is a player
                    // choice for that face, not a through-route, even
                    // when this end still says LINK.
                    boolean through = other.getValue(
                        PipeBlock.SIDES.get(d.getOpposite())) == PipeSide.LINK;
                    if (through && pipe.kind.carries(resource)
                            && seen.size() < limit && !seen.containsKey(next)) {
                        seen.put(next, distance + 1);
                        route.add(next.asLong());
                        queue.add(next);
                    }
                } else if (!other.isAir()) {
                    // One entry per machine face, nearest route wins,
                    // however many pipes touch it.
                    Target target = new Target(next, d.getOpposite(), distance);
                    targets.merge(target.key(), target,
                        (a, b) -> a.distance() <= b.distance() ? a : b);
                }
            }
        }
        return new Search(new ArrayList<>(targets.values()), footprint,
            route, unloaded);
    }

    private PipeNetwork() {}
}
