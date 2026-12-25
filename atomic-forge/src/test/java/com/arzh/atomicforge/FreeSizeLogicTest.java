package com.arzh.atomicforge;
import com.arzh.atomicforge.multiblock.FreeSizeLogic;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class FreeSizeLogicTest {
    @Test void speedAndCosts() {
        assertEquals(1.0, FreeSizeLogic.speed(19, 19), 1e-9);
        assertEquals(1.0, FreeSizeLogic.speed(12, 19), 1e-9);
        assertEquals(2.0, FreeSizeLogic.speed(76, 19), 1e-9);
        assertEquals(100, FreeSizeLogic.energyPerTick(100, 1.0));
        assertEquals(283, FreeSizeLogic.energyPerTick(100, 2.0));
        assertEquals(100, FreeSizeLogic.coolantRateMbPerSec(50, 2.0));
        assertEquals(10, FreeSizeLogic.idleDrainFePerTick(2.0));
    }
    @Test void gatesAndLegacy() {
        assertTrue(FreeSizeLogic.gatesMet(7, 14, 7, 14));
        assertFalse(FreeSizeLogic.gatesMet(7, 13, 7, 14));
        assertFalse(FreeSizeLogic.gatesMet(10, 100, 11, 48));
        assertArrayEquals(new int[]{7, 14}, FreeSizeLogic.legacyGates(7));
        assertArrayEquals(new int[]{11, 48}, FreeSizeLogic.legacyGates(11));
        assertArrayEquals(new int[]{16, 80}, FreeSizeLogic.legacyGates(16));
    }
    @Test void kinds() {
        var d = new FreeSizeLogic.Dims(3, 3, 1, 3);
        assertEquals(7, d.width()); assertEquals(5, d.height());
        assertEquals(FreeSizeLogic.CellKind.CONTROLLER,
            FreeSizeLogic.kindAt(d, 3, 1, 6));
        assertEquals(FreeSizeLogic.CellKind.EDGE,
            FreeSizeLogic.kindAt(d, 0, 0, 0));
        assertEquals(FreeSizeLogic.CellKind.INTERIOR,
            FreeSizeLogic.kindAt(d, 3, 2, 3));
        assertEquals(FreeSizeLogic.CellKind.SHELL_FLOOR_ROOF,
            FreeSizeLogic.kindAt(d, 3, 0, 3));
        assertEquals(FreeSizeLogic.CellKind.SHELL_WALL,
            FreeSizeLogic.kindAt(d, 0, 2, 3));
    }
    @Test void candidatesAndClamps() {
        var c = FreeSizeLogic.candidates(java.util.List.of(10), java.util.List.of(10), java.util.List.of(5), java.util.List.of(5), 7, 64, 5, 32, 0, 0);
        assertFalse(c.isEmpty());
        assertEquals(21, c.get(0).width());
        assertEquals(7, FreeSizeLogic.clampMaxWidth(3));
        assertEquals(128, FreeSizeLogic.clampMaxWidth(999));
        assertEquals(5, FreeSizeLogic.clampMaxHeight(1));
    }
    @Test void coilPulseInverse() {
        for (int n : new int[]{7, 8, 16, 64})
            for (int i = 0; i < com.arzh.atomicforge.multiblock.CoilPulse.perimeter(n); i++) {
                int[] xz = com.arzh.atomicforge.multiblock.CoilPulse.posAtIndex(n, i);
                assertEquals(i, com.arzh.atomicforge.multiblock.CoilPulse.indexAt(n, xz[0], xz[1]));
            }
    }
}
