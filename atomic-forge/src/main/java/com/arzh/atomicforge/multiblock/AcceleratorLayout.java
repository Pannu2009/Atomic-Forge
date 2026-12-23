package com.arzh.atomicforge.multiblock;
import java.util.ArrayList;
import java.util.List;
/**
 * Pure accelerator ring layout (no Minecraft classes, unit-testable).
 * Local frame: footprint x,z in [0,size), controller on the south edge
 * (z = size-1). Corners are structural frame, other perimeter cells are
 * coil-or-port, interior is the empty central chamber.
 */
public final class AcceleratorLayout {
    public enum CellKind { CONTROLLER, FRAME, COIL_OR_PORT, INTERIOR }
    public record Cell(int x, int z, CellKind kind) {}
    private AcceleratorLayout() {}
    public static boolean isSupported(int size) {
        for (AcceleratorSize s : AcceleratorSize.values()) if (s.size() == size) return true;
        return false;
    }
    public static CellKind kindAt(int size, int controllerX, int x, int z) {
        if (x < 0 || z < 0 || x >= size || z >= size)
            throw new IllegalArgumentException("outside footprint");
        if (z == size - 1 && x == controllerX) return CellKind.CONTROLLER;
        boolean corner = (x == 0 || x == size - 1) && (z == 0 || z == size - 1);
        if (corner) return CellKind.FRAME;
        boolean perimeter = x == 0 || z == 0 || x == size - 1 || z == size - 1;
        return perimeter ? CellKind.COIL_OR_PORT : CellKind.INTERIOR;
    }
    public static List<Cell> cells(int size, int controllerX) {
        if (!isSupported(size)) throw new IllegalArgumentException("unsupported size " + size);
        List<Cell> out = new ArrayList<>(size * size);
        for (int z = 0; z < size; z++)
            for (int x = 0; x < size; x++)
                out.add(new Cell(x, z, kindAt(size, controllerX, x, z)));
        return out;
    }
    /** Ports may replace any non-corner perimeter cell except the controller. */
    public static boolean portAllowed(int size, int controllerX, int x, int z) {
        return kindAt(size, controllerX, x, z) == CellKind.COIL_OR_PORT;
    }
    /**
     * Rotate a local offset (dx = x-controllerX, dz = z-(size-1), dz <= 0)
     * into world offsets for a controller facing. Facing codes:
     * 0=south (ring extends north), 1=north, 2=east, 3=west.
     */
    public static int[] rotate(int facingCode, int dx, int dz) {
        return switch (facingCode) {
            case 0 -> new int[]{dx, dz};
            case 1 -> new int[]{-dx, -dz};
            case 2 -> new int[]{dz, -dx};
            case 3 -> new int[]{-dz, dx};
            default -> throw new IllegalArgumentException("facing " + facingCode);
        };
    }
}
