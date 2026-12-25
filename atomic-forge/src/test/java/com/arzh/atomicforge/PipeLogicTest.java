package com.arzh.atomicforge;

import static org.junit.jupiter.api.Assertions.*;

import com.arzh.atomicforge.pipe.PipeLogic;
import com.arzh.atomicforge.pipe.PipeLogic.Distribution;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class PipeLogicTest {
    private static List<Integer> order(Distribution mode, int turn) {
        return PipeLogic.order(List.of(3, 1, 2), i -> i, mode, turn, new Random(1));
    }
    @Test void distribution() {
        assertEquals(List.of(1, 2, 3), order(Distribution.NEAREST, 0));
        assertEquals(List.of(3, 2, 1), order(Distribution.FURTHEST, 0));
        assertEquals(List.of(1, 2, 3), order(Distribution.ROUND_ROBIN, 1));
        assertEquals(List.of(3, 1, 2), order(Distribution.ROUND_ROBIN, 3));
        assertEquals(3, order(Distribution.RANDOM, 0).size());
    }
    @Test void kindsAndRedstone() {
        assertFalse(PipeLogic.Kind.ITEM.joins(PipeLogic.Kind.FLUID));
        assertTrue(PipeLogic.Kind.ITEM.joins(PipeLogic.Kind.UNIVERSAL));
        assertTrue(PipeLogic.Redstone.POWERED.allows(true));
        assertFalse(PipeLogic.Redstone.UNPOWERED.allows(true));
    }
}
