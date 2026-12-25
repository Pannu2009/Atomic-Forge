package com.arzh.atomicforge;

import static org.junit.jupiter.api.Assertions.*;

import com.arzh.atomicforge.pipe.PipeLogic;
import com.arzh.atomicforge.pipe.PipeLogic.Distribution;
import java.util.List;
import java.util.Set;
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
    @Test void roundRobinStartsAfterLastServed() {
        var targets = List.of("a", "b", "c");
        java.util.function.ToIntFunction<String> dist = t -> 0;
        assertEquals(List.of("a", "b", "c"), PipeLogic.orderAfter(
            targets, dist, t -> t, Distribution.ROUND_ROBIN, null, new Random(1)));
        assertEquals(List.of("b", "c", "a"), PipeLogic.orderAfter(
            targets, dist, t -> t, Distribution.ROUND_ROBIN, "a", new Random(1)));
        assertEquals(List.of("a", "b", "c"), PipeLogic.orderAfter(
            targets, dist, t -> t, Distribution.ROUND_ROBIN, "c", new Random(1)));
        // Last-served destination removed: restart at the front, no skip.
        assertEquals(List.of("a", "c"), PipeLogic.orderAfter(
            List.of("a", "c"), dist, t -> t, Distribution.ROUND_ROBIN, "b",
            new Random(1)));
        // Destination added: still continues after the last served.
        assertEquals(List.of("c", "d", "a", "b"), PipeLogic.orderAfter(
            List.of("a", "b", "c", "d"), dist, t -> t,
            Distribution.ROUND_ROBIN, "b", new Random(1)));
    }
    @Test void filters() {
        // Empty filter passes everything in both modes.
        assertTrue(PipeLogic.filterAllows(List.of("", ""), true, "minecraft:iron_ingot"));
        assertTrue(PipeLogic.filterAllows(List.of(), false, "minecraft:iron_ingot"));
        var entries = List.of("minecraft:iron_ingot", "");
        assertTrue(PipeLogic.filterAllows(entries, true, "minecraft:iron_ingot"));
        assertFalse(PipeLogic.filterAllows(entries, true, "minecraft:gold_ingot"));
        assertFalse(PipeLogic.filterAllows(entries, false, "minecraft:iron_ingot"));
        assertTrue(PipeLogic.filterAllows(entries, false, "minecraft:gold_ingot"));
    }
    @Test void clampAccepted() {
        assertEquals(5, PipeLogic.clampAccepted(9, 5));
        assertEquals(0, PipeLogic.clampAccepted(-3, 5));
        assertEquals(3, PipeLogic.clampAccepted(3, 5));
    }
    private static long pack(int x, int y, int z) {
        return ((long) x & 0x3FFFFFFL) << 38
            | ((long) z & 0x3FFFFFFL) << 12 | ((long) y & 0xFFFL);
    }
    @Test void packedAdjacency() {
        assertTrue(PipeLogic.packedAdjacentOrEqual(pack(1, 2, 3), pack(1, 2, 3)));
        assertTrue(PipeLogic.packedAdjacentOrEqual(pack(1, 2, 3), pack(2, 2, 3)));
        assertTrue(PipeLogic.packedAdjacentOrEqual(pack(-1, -5, -1), pack(-1, -4, -1)));
        assertFalse(PipeLogic.packedAdjacentOrEqual(pack(1, 2, 3), pack(3, 2, 3)));
        assertFalse(PipeLogic.packedAdjacentOrEqual(pack(1, 2, 3), pack(2, 3, 3)));
    }
    @Test void changeLogIsScoped() {
        var log = new PipeLogic.ChangeLog();
        Set<Long> footprint = Set.of(pack(0, 64, 0), pack(1, 64, 0));
        long since = log.currentSeq();
        log.record("minecraft:overworld", pack(500, 64, 500));
        assertFalse(log.affects("minecraft:overworld", footprint, since));
        log.record("minecraft:the_nether", pack(0, 64, 0));
        assertFalse(log.affects("minecraft:overworld", footprint, since));
        log.record("minecraft:overworld", pack(2, 64, 0));
        assertTrue(log.affects("minecraft:overworld", footprint, since));
        // Nothing new since the latest change.
        assertFalse(log.affects("minecraft:overworld", footprint,
            log.currentSeq()));
    }
    @Test void kindsAndRedstone() {
        assertFalse(PipeLogic.Kind.ITEM.joins(PipeLogic.Kind.FLUID));
        assertTrue(PipeLogic.Kind.ITEM.joins(PipeLogic.Kind.UNIVERSAL));
        assertTrue(PipeLogic.Redstone.POWERED.allows(true));
        assertFalse(PipeLogic.Redstone.UNPOWERED.allows(true));
    }
}
