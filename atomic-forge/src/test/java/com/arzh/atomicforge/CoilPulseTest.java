package com.arzh.atomicforge;
import com.arzh.atomicforge.multiblock.AcceleratorSize;
import com.arzh.atomicforge.multiblock.CoilPulse;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Phase math for the travelling coil pulse: adjacent blocks must meet
 *  seamlessly (end of one == start of next), including the wrap. */
class CoilPulseTest {
    private static final double EPS = 1e-9;

    @Test void indexCoversPerimeterExactlyOnce() {
        for (AcceleratorSize s : AcceleratorSize.values()) {
            int n = s.size(), p = CoilPulse.perimeter(n);
            assertEquals(s.perimeterCells(), p);
            boolean[] seen = new boolean[p];
            int cells = 0;
            for (int z = 0; z < n; z++)
                for (int x = 0; x < n; x++) {
                    if (!CoilPulse.isPerimeter(n, x, z)) continue;
                    cells++;
                    int idx = CoilPulse.indexAt(n, x, z);
                    assertTrue(idx >= 0 && idx < p, "index in range");
                    assertFalse(seen[idx], "index unique");
                    seen[idx] = true;
                }
            assertEquals(p, cells);
        }
    }

    @Test void indexRunsClockwiseFromNorthWestCorner() {
        int n = 7;
        assertEquals(0, CoilPulse.indexAt(n, 0, 0));    // NW corner
        assertEquals(6, CoilPulse.indexAt(n, 6, 0));    // NE corner
        assertEquals(12, CoilPulse.indexAt(n, 6, 6));   // SE corner
        assertEquals(18, CoilPulse.indexAt(n, 0, 6));   // SW corner
        assertEquals(3, CoilPulse.indexAt(n, 3, 0));    // north edge
        assertEquals(9, CoilPulse.indexAt(n, 6, 3));    // east edge
        assertEquals(15, CoilPulse.indexAt(n, 3, 6));   // south edge (controller)
        assertEquals(21, CoilPulse.indexAt(n, 0, 3));   // west edge
        // Consecutive cells along each straight edge differ by one index
        // and step in the travel direction.
        for (int x = 0; x < n - 1; x++)
            assertEquals(CoilPulse.indexAt(n, x, 0) + 1, CoilPulse.indexAt(n, x + 1, 0));
        for (int z = 0; z < n - 1; z++)
            assertEquals(CoilPulse.indexAt(n, n - 1, z) + 1, CoilPulse.indexAt(n, n - 1, z + 1));
        assertArrayEquals(new int[]{1, 0}, CoilPulse.travelDir(n, 3, 0));
        assertArrayEquals(new int[]{0, 1}, CoilPulse.travelDir(n, 6, 3));
        assertArrayEquals(new int[]{-1, 0}, CoilPulse.travelDir(n, 3, 6));
        assertArrayEquals(new int[]{0, -1}, CoilPulse.travelDir(n, 0, 3));
        assertArrayEquals(new int[]{0, -1}, CoilPulse.outwardDir(n, 3, 0));
        assertArrayEquals(new int[]{1, 0}, CoilPulse.outwardDir(n, 6, 3));
        assertArrayEquals(new int[]{0, 1}, CoilPulse.outwardDir(n, 3, 6));
        assertArrayEquals(new int[]{-1, 0}, CoilPulse.outwardDir(n, 0, 3));
    }

    @Test void adjacentEdgeCoordinatesAndBrightnessMatch() {
        // The core sync property: for every block i (including the last,
        // wrapping to block 0) and every head position, the brightness at
        // i's trailing edge (t=1) equals the brightness at the next
        // block's leading edge (t=0). One block's end is the next's start.
        for (AcceleratorSize s : AcceleratorSize.values()) {
            int p = CoilPulse.perimeter(s.size());
            for (int i = 0; i < p; i++) {
                int next = (i + 1) % p;
                double endU = CoilPulse.coordinate(i, 1.0, p);
                double startU = CoilPulse.coordinate(next, 0.0, p);
                // Equal as ring coordinates: identical, or 1.0 vs 0.0 at wrap.
                assertEquals(0.0, Math.abs(endU - startU) % 1.0, EPS);
                for (double ticks = 0; ticks < 400; ticks += 7.3) {
                    double head = CoilPulse.headAt(ticks, p);
                    assertEquals(
                        CoilPulse.brightness(endU, head, p),
                        CoilPulse.brightness(startU, head, p), EPS,
                        "seam at block " + i + " ticks " + ticks);
                }
            }
        }
    }

    @Test void brightnessPeaksAtHeadAndDecaysBehind() {
        int p = CoilPulse.perimeter(11);
        double head = 0.4;
        assertEquals(1.0, CoilPulse.brightness(head, head, p), EPS);
        double oneBehind = CoilPulse.brightness(head - 1.0 / p, head, p);
        double threeBehind = CoilPulse.brightness(head - 3.0 / p, head, p);
        assertTrue(oneBehind < 1.0 && threeBehind < oneBehind);
        assertEquals(Math.exp(-1.0 / CoilPulse.TAIL_BLOCKS), oneBehind, EPS);
        // Just ahead of the head the ring is dark: no pop as it arrives.
        assertTrue(CoilPulse.brightness(head + 0.5 / p, head, p) < 1e-5);
        // Periodic in u: u and u+1 are the same point on the ring.
        assertEquals(CoilPulse.brightness(0.25, head, p),
            CoilPulse.brightness(1.25, head, p), EPS);
    }

    @Test void headAdvancesAtConstantBlocksPerTickAndWraps() {
        for (AcceleratorSize s : AcceleratorSize.values()) {
            int p = CoilPulse.perimeter(s.size());
            double lapTicks = p / CoilPulse.BLOCKS_PER_TICK;
            assertEquals(0.0, CoilPulse.headAt(0, p), EPS);
            assertEquals(CoilPulse.headAt(37.5, p),
                CoilPulse.headAt(37.5 + lapTicks, p), EPS, "one lap wraps");
            assertEquals(CoilPulse.headAt(37.5, p),
                CoilPulse.headAt(37.5 + 10 * lapTicks, p), EPS, "ten laps wrap");
            // Half a lap puts the head opposite; head stays in [0,1).
            assertEquals(0.5, CoilPulse.headAt(lapTicks / 2, p), EPS);
            for (double ticks = -50; ticks < 1000; ticks += 13.7) {
                double h = CoilPulse.headAt(ticks, p);
                assertTrue(h >= 0.0 && h < 1.0);
            }
            // Same blocks-per-tick on every size: after 4 ticks the head
            // has moved exactly one block (1/perimeter of the ring).
            assertEquals(1.0 / p, CoilPulse.headAt(4, p), EPS);
        }
    }

    @Test void rejectsNonPerimeterAndBadInputs() {
        assertThrows(IllegalArgumentException.class, () -> CoilPulse.indexAt(7, 3, 3));
        assertThrows(IllegalArgumentException.class, () -> CoilPulse.indexAt(7, -1, 0));
        assertThrows(IllegalArgumentException.class, () -> CoilPulse.travelDir(11, 5, 5));
        assertThrows(IllegalArgumentException.class, () -> CoilPulse.coordinate(0, 1.5, 24));
        assertThrows(IllegalArgumentException.class, () -> CoilPulse.headAt(0, 0));
        assertThrows(IllegalArgumentException.class, () -> CoilPulse.brightness(0, 0, -1));
    }
}
