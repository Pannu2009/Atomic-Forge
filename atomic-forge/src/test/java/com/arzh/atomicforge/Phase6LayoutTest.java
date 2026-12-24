package com.arzh.atomicforge;
import com.arzh.atomicforge.multiblock.AcceleratorLayout;
import com.arzh.atomicforge.multiblock.AcceleratorLayout.CellKind;
import com.arzh.atomicforge.multiblock.AcceleratorSize;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class Phase6LayoutTest {
    @Test void threeDimensionalCounts() {
        // frame, coil/port, controller, total blocks per approved diagrams
        assertCounts(AcceleratorSize.EXPERIMENTAL, 85, 19, 65, 170);
        assertCounts(AcceleratorSize.INDUSTRIAL, 181, 71, 189, 442);
        assertCounts(AcceleratorSize.ADVANCED, 344, 167, 420, 932);
    }
    private void assertCounts(AcceleratorSize s, long frame, long coil,
            long glass, long blocks) {
        for (int cx : s.controllerOffsets()) {
            var cells = AcceleratorLayout.cells3d(s.size(), cx);
            assertEquals(s.size() * s.size() * s.height(), cells.size());
            assertEquals(frame, cells.stream()
                .filter(c -> c.kind() == CellKind.FRAME).count());
            assertEquals(coil, cells.stream()
                .filter(c -> c.kind() == CellKind.COIL_OR_PORT).count());
            assertEquals(glass, cells.stream()
                .filter(c -> c.kind() == CellKind.GLASS).count());
            assertEquals(1, cells.stream()
                .filter(c -> c.kind() == CellKind.CONTROLLER).count());
            assertEquals(blocks, cells.stream()
                .filter(c -> c.kind() != CellKind.INTERIOR).count());
        }
    }
    @Test void heightsAndControllerLayer() {
        assertEquals(5, AcceleratorSize.EXPERIMENTAL.height());
        assertEquals(7, AcceleratorSize.INDUSTRIAL.height());
        assertEquals(9, AcceleratorSize.ADVANCED.height());
        // 0.6.1: exactly one coil layer on the frame floor (y=1),
        // controller in that layer, Atomic Glass sides/roof, pillars + top ring.
        assertEquals(1, AcceleratorSize.EXPERIMENTAL.coilLayers());
        assertEquals(2, AcceleratorSize.INDUSTRIAL.coilLayers());
        assertEquals(3, AcceleratorSize.ADVANCED.coilLayers());
        assertEquals(CellKind.CONTROLLER,
            AcceleratorLayout.kindAt3(7, 3, 3, 1, 6));
        assertEquals(CellKind.COIL_OR_PORT,
            AcceleratorLayout.kindAt3(7, 3, 0, 1, 3));
        assertEquals(CellKind.GLASS,
            AcceleratorLayout.kindAt3(7, 3, 0, 2, 3));
        assertEquals(CellKind.FRAME,
            AcceleratorLayout.kindAt3(7, 3, 0, 3, 0));
        assertEquals(CellKind.FRAME, AcceleratorLayout.kindAt3(7, 3, 3, 0, 3));
        assertEquals(CellKind.GLASS, AcceleratorLayout.kindAt3(7, 3, 3, 4, 3));
        assertEquals(CellKind.FRAME, AcceleratorLayout.kindAt3(7, 3, 0, 4, 0));
        assertEquals(CellKind.COIL_OR_PORT,
            AcceleratorLayout.kindAt3(11, 5, 0, 2, 5));
        assertEquals(CellKind.GLASS,
            AcceleratorLayout.kindAt3(11, 5, 0, 3, 5));
        assertEquals(CellKind.COIL_OR_PORT,
            AcceleratorLayout.kindAt3(16, 7, 0, 3, 8));
        assertEquals(CellKind.GLASS,
            AcceleratorLayout.kindAt3(16, 7, 0, 4, 8));
        assertThrows(IllegalArgumentException.class,
            () -> AcceleratorLayout.kindAt3(7, 3, 0, 5, 0));
    }
}
