package com.arzh.atomicforge.pipe;

import com.arzh.atomicforge.pipe.PipeLogic.Resource;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Finds the machines a network can insert into. Never loads chunks. */
final class PipeNetwork {
    /** A machine face reachable through the pipes. */
    record Target(BlockPos pos, Direction face, int distance) {}

    /** Bumped on any pipe or neighbour change, so cached searches are redone. */
    private static long version;

    static void changed() { version++; }
    static long version() { return version; }

    static List<Target> find(Level level, BlockPos start, Resource resource) {
        List<Target> targets = new ArrayList<>();
        Map<BlockPos, Integer> seen = new HashMap<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        seen.put(start, 0);
        queue.add(start);
        int limit = PipeConfig.MAX_PIPES.get();
        while (!queue.isEmpty()) {
            BlockPos pos = queue.poll();
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof PipeBlock)) continue;
            int distance = seen.get(pos);
            for (Direction d : Direction.values()) {
                if (state.getValue(PipeBlock.SIDES.get(d)) != PipeSide.LINK) continue;
                BlockPos next = pos.relative(d);
                if (!level.isLoaded(next)) continue;
                if (level.getBlockState(next).getBlock() instanceof PipeBlock pipe) {
                    if (pipe.kind.carries(resource) && seen.size() < limit
                            && !seen.containsKey(next)) {
                        seen.put(next, distance + 1);
                        queue.add(next);
                    }
                } else {
                    targets.add(new Target(next, d.getOpposite(), distance));
                }
            }
        }
        return targets;
    }

    private PipeNetwork() {}
}
