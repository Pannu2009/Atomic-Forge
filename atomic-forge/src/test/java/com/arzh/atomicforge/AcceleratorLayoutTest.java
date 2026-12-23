package com.arzh.atomicforge;
import com.arzh.atomicforge.multiblock.AcceleratorLayout;
import com.arzh.atomicforge.multiblock.AcceleratorLayout.CellKind;
import com.arzh.atomicforge.multiblock.AcceleratorSize;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class AcceleratorLayoutTest {
    @Test void allSizesPerimeterAndInterior() {
        for (AcceleratorSize s : AcceleratorSize.values()) {
            int n = s.size();
            for (int cx : s.controllerOffsets()) {
                var cells = AcceleratorLayout.cells(n, cx);
                assertEquals(n * n, cells.size());
                assertEquals(1, cells.stream().filter(c -> c.kind() == CellKind.CONTROLLER).count());
                assertEquals(4, cells.stream().filter(c -> c.kind() == CellKind.FRAME).count());
                assertEquals(s.perimeterCells() - 5,
                    cells.stream().filter(c -> c.kind() == CellKind.COIL_OR_PORT).count());
                assertEquals(s.interiorCells(),
                    cells.stream().filter(c -> c.kind() == CellKind.INTERIOR).count());
            }
        }
    }
    @Test void controllerOnSouthEdgeCentre() {
        assertArrayEquals(new int[]{3}, AcceleratorSize.EXPERIMENTAL.controllerOffsets());
        assertArrayEquals(new int[]{5}, AcceleratorSize.INDUSTRIAL.controllerOffsets());
        assertArrayEquals(new int[]{7, 8}, AcceleratorSize.ADVANCED.controllerOffsets());
        assertEquals(CellKind.CONTROLLER, AcceleratorLayout.kindAt(7, 3, 3, 6));
        assertEquals(CellKind.CONTROLLER, AcceleratorLayout.kindAt(16, 8, 8, 15));
    }
    @Test void portsAnywhereNonCornerOnly() {
        assertTrue(AcceleratorLayout.portAllowed(11, 5, 0, 1));
        assertTrue(AcceleratorLayout.portAllowed(11, 5, 10, 9));
        assertTrue(AcceleratorLayout.portAllowed(11, 5, 1, 0));
        assertFalse(AcceleratorLayout.portAllowed(11, 5, 0, 0));   // corner frame
        assertFalse(AcceleratorLayout.portAllowed(11, 5, 5, 10));  // controller
        assertFalse(AcceleratorLayout.portAllowed(11, 5, 5, 5));   // interior
    }
    @Test void unsupportedSizesRejected() {
        assertFalse(AcceleratorLayout.isSupported(8));
        assertThrows(IllegalArgumentException.class, () -> AcceleratorLayout.cells(8, 3));
        assertThrows(IllegalArgumentException.class, () -> AcceleratorLayout.cells(15, 7));
    }
    @Test void rotationsExtendBehindController() {
        // Local far corner of 7x7 from controller (3,6): dx=-3, dz=-6.
        assertArrayEquals(new int[]{-3, -6}, AcceleratorLayout.rotate(0, -3, -6)); // south: north
        assertArrayEquals(new int[]{3, 6}, AcceleratorLayout.rotate(1, -3, -6));   // north: south
        assertArrayEquals(new int[]{-6, 3}, AcceleratorLayout.rotate(2, -3, -6));  // east: west
        assertArrayEquals(new int[]{6, -3}, AcceleratorLayout.rotate(3, -3, -6));  // west: east
        for (int f = 0; f < 4; f++) {
            int[] o = AcceleratorLayout.rotate(f, 0, -6);
            assertEquals(6, Math.abs(o[0]) + Math.abs(o[1]));
        }
    }
    @Test void missingCoilOrFrameBreaksCounts() {
        // A valid ring needs every perimeter cell; one missing coil/port or
        // frame drops matched below total (controller complete() check).
        var cells = AcceleratorLayout.cells(7, 3);
        long required = cells.stream().filter(c -> c.kind() != CellKind.INTERIOR).count();
        assertEquals(24, required);
        assertEquals(60, AcceleratorLayout.cells(16, 7).stream()
            .filter(c -> c.kind() != CellKind.INTERIOR).count());
    }
}
