package com.arzh.atomicforge.multiblock;

/**
 * Pure phase math for the travelling pulse on a formed coil ring
 * (no Minecraft classes, unit-testable).
 *
 * Why not an animated texture: a .png.mcmeta animation is global - every
 * block using that texture shows the same frame at the same time, with no
 * per-block phase offset - so it can never make a pulse travel from block
 * to block. The formed coil textures are also static 64x64 with no mcmeta.
 * The pulse is therefore code-driven: a client renderer overlay whose
 * brightness is a function of one shared phase.
 *
 * Shared phase: every perimeter cell owns a coordinate u in [0,1),
 * u = (index + t) / perimeter, where index is the cell's position around
 * the ring (clockwise from above, starting at the local north-west corner)
 * and t in [0,1] is the position across that one block in the direction of
 * travel. The pulse head sits at head(ticks) and brightness falls off
 * behind it. Because the trailing edge of block i (t=1) and the leading
 * edge of block i+1 (t=0) evaluate the exact same u, (i+1)/perimeter,
 * their brightness is identical at every instant: the end of one block
 * matches the start of the next, including across the wrap from the last
 * cell back to index 0. Corners (frame), the controller and ports consume
 * perimeter slots like any other cell, so spacing and timing stay uniform
 * even though the overlay is only drawn on formed coils.
 *
 * Local frame matches AcceleratorLayout: x,z in [0,size), controller on
 * the south edge (z = size-1).
 */
public final class CoilPulse {
    /** Pulse speed at idle speed multiplier 1.0, in blocks per tick.
     *  The renderer feeds accumulated ticks whose rate already eases
     *  between idle and running, so the head never jumps on start/stop. */
    public static final double BLOCKS_PER_TICK = 0.25;
    /** Brightness e-folding length behind the head, in blocks. */
    public static final double TAIL_BLOCKS = 2.5;

    private CoilPulse() {}

    public static int perimeter(int size) {
        if (size < 3) throw new IllegalArgumentException("size " + size);
        return 4 * size - 4;
    }

    public static boolean isPerimeter(int size, int x, int z) {
        return x >= 0 && z >= 0 && x < size && z < size
            && (x == 0 || z == 0 || x == size - 1 || z == size - 1);
    }

    /**
     * Clockwise index around the ring, viewed from above:
     * north edge west->east, east edge north->south,
     * south edge east->west, west edge south->north.
     */
    public static int indexAt(int size, int x, int z) {
        if (!isPerimeter(size, x, z))
            throw new IllegalArgumentException("not a perimeter cell " + x + "," + z);
        int n = size - 1; // last row/column index; also cells per edge - 1
        if (z == 0) return x;
        if (x == n) return n + z;
        if (z == n) return 2 * n + (n - x);
        return 3 * n + (n - z); // x == 0
    }

    /** Local direction of travel for a perimeter cell, as {dx, dz}. */
    public static int[] travelDir(int size, int x, int z) {
        if (!isPerimeter(size, x, z))
            throw new IllegalArgumentException("not a perimeter cell " + x + "," + z);
        int n = size - 1;
        if (z == 0 && x < n) return new int[]{1, 0};
        if (x == n && z < n) return new int[]{0, 1};
        if (z == n && x > 0) return new int[]{-1, 0};
        return new int[]{0, -1}; // west edge, incl. north-west corner wrap
    }

    /** Local outward normal for a perimeter cell, as {dx, dz}.
     *  Corners report the normal of the edge the pulse departs on;
     *  corners are frame blocks and are never drawn. */
    public static int[] outwardDir(int size, int x, int z) {
        if (!isPerimeter(size, x, z))
            throw new IllegalArgumentException("not a perimeter cell " + x + "," + z);
        int n = size - 1;
        if (z == 0 && x < n) return new int[]{0, -1};
        if (x == n && z < n) return new int[]{1, 0};
        if (z == n && x > 0) return new int[]{0, 1};
        return new int[]{-1, 0};
    }

    /** Ring coordinate of a point t across block index, in [0,1] for
     *  t in [0,1]; coordinate(i, 1) == coordinate(i+1, 0) exactly. */
    public static double coordinate(int index, double t, int perimeter) {
        if (perimeter <= 0) throw new IllegalArgumentException("perimeter " + perimeter);
        if (t < 0.0 || t > 1.0) throw new IllegalArgumentException("t " + t);
        return (index + t) / perimeter;
    }

    /** Head position in [0,1) after the given accumulated ticks.
     *  One lap takes perimeter / BLOCKS_PER_TICK ticks, so the pulse
     *  moves at the same blocks-per-tick on every ring size. */
    public static double headAt(double ticks, int perimeter) {
        if (perimeter <= 0) throw new IllegalArgumentException("perimeter " + perimeter);
        return frac(ticks * BLOCKS_PER_TICK / perimeter);
    }

    /**
     * Brightness in (0,1] at ring coordinate u for a head at head:
     * 1 at the head, decaying exponentially behind it (against the
     * direction of travel), effectively 0 just ahead of it.
     * Periodic in both arguments with period 1, which is what makes
     * the wrap seam (last block -> first block) continuous.
     */
    public static double brightness(double u, double head, int perimeter) {
        if (perimeter <= 0) throw new IllegalArgumentException("perimeter " + perimeter);
        double behindBlocks = frac(head - u) * perimeter;
        return Math.exp(-behindBlocks / TAIL_BLOCKS);
    }

    /** Inverse of indexAt: {x,z} for a perimeter index (wraps). */
    public static int[] posAtIndex(int size, int index) {
        int per = perimeter(size);
        int i = ((index % per) + per) % per;
        int n = size - 1;
        if (i < n) return new int[]{i, 0};
        if (i < 2 * n) return new int[]{n, i - n};
        if (i < 3 * n) return new int[]{n - (i - 2 * n), n};
        return new int[]{0, n - (i - 3 * n)};
    }

    static double frac(double v) {
        return v - Math.floor(v);
    }
}
