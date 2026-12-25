package com.arzh.atomicforge.machine;
/**
 * Pure containment test for "could this changed block belong to an
 * accelerator around this controller?" (unit-testable). The box is
 * the union of all three tiers (7x7x5 / 11x11x7 / 16x16x9) in the
 * controller's local frame, rotated by facing, so a glass break, an
 * interior obstruction or a completing placement anywhere in any
 * tier requests revalidation, while unrelated changes nearby do not.
 * Local frame matches AcceleratorLayout: controller on the south edge
 * at layer 1, ring extends north (dz in [-15, 0]), dx in [-8, 8]
 * (16-wide tier with either centre controller cell), dy in [-1, 7]
 * (frame floor below the controller to the 16-tier roof).
 * Facing codes match the controller: 0=south, 1=north, 2=east, 3=west.
 */
public final class StructureBounds {
    private StructureBounds() {}
    public static boolean contains(int facingCode, int dx, int dy, int dz) {
        if (dy < -1 || dy > 7) return false;
        int localX, localZ;
        switch (facingCode) {
            case 0 -> { localX = dx; localZ = dz; }
            case 1 -> { localX = -dx; localZ = -dz; }
            // rotate(2, lx, lz) = (lz, -lx); invert it.
            case 2 -> { localX = -dz; localZ = dx; }
            // rotate(3, lx, lz) = (-lz, lx); invert it.
            case 3 -> { localX = dz; localZ = -dx; }
            default -> { return false; }
        }
        return localX >= -8 && localX <= 8
            && localZ >= -15 && localZ <= 0;
    }
}
