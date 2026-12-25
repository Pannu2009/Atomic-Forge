package com.arzh.atomicforge.machine;
/** Pure containment test for free-size accelerators: union of all
 *  possible boxes around a controller (width up to 128 config cap,
 *  height up to 32). Local frame: controller on south wall, ring
 *  extends north (localZ in [-127,0]), localX in [-126,126],
 *  dy in [-31,31]. Facing codes 0=south,1=north,2=east,3=west. */
public final class StructureBounds {
    private StructureBounds() {}
    public static boolean contains(int facingCode, int dx, int dy, int dz) {
        if (dy < -31 || dy > 31) return false;
        int localX, localZ;
        switch (facingCode) {
            case 0 -> { localX = dx; localZ = dz; }
            case 1 -> { localX = -dx; localZ = -dz; }
            case 2 -> { localX = -dz; localZ = dx; }
            case 3 -> { localX = dz; localZ = -dx; }
            default -> { return false; }
        }
        return localX >= -126 && localX <= 126
            && localZ >= -127 && localZ <= 0;
    }
}
