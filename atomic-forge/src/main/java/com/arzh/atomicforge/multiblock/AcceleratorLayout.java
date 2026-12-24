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
    public enum CellKind { CONTROLLER, FRAME, COIL_OR_PORT, GLASS, INTERIOR }
    public record Cell(int x, int z, CellKind kind) {}
    public record Cell3(int x, int y, int z, CellKind kind) {}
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

    public static int heightFor(int size) {
        for (AcceleratorSize s : AcceleratorSize.values())
            if (s.size() == size) return s.height();
        throw new IllegalArgumentException("unsupported size " + size);
    }
    /** 3D kind (vision image): y=0 full frame floor; coil/port ring
     *  layer(s) directly on the floor (7x7: exactly one), controller
     *  front-centre in the first coil layer; frame corner pillars rise
     *  to a frame top ring; tinted-glass sides above coils and tinted-glass roof;
     *  central chamber stays empty for the hologram orb. */
    public static CellKind kindAt3(int size, int controllerX, int x, int y, int z) {
        AcceleratorSize tier = null;
        for (AcceleratorSize s : AcceleratorSize.values())
            if (s.size() == size) tier = s;
        int h = heightFor(size);
        if (x < 0 || z < 0 || x >= size || z >= size || y < 0 || y >= h)
            throw new IllegalArgumentException("outside 3D bounds");
        if (y == 0) return CellKind.FRAME;
        boolean corner = (x == 0 || x == size - 1) && (z == 0 || z == size - 1);
        boolean perimeter = x == 0 || z == 0 || x == size - 1 || z == size - 1;
        if (y == h - 1) return perimeter ? CellKind.FRAME : CellKind.GLASS;
        if (corner) return CellKind.FRAME;
        if (y == tier.controllerLayer() && z == size - 1 && x == controllerX)
            return CellKind.CONTROLLER;
        if (y <= tier.coilLayers())
            return perimeter ? CellKind.COIL_OR_PORT : CellKind.INTERIOR;
        return perimeter ? CellKind.GLASS : CellKind.INTERIOR;
    }
    public static List<Cell3> cells3d(int size, int controllerX) {
        int h = heightFor(size);
        List<Cell3> out = new ArrayList<>(size * size * h);
        for (int y = 0; y < h; y++)
            for (int z = 0; z < size; z++)
                for (int x = 0; x < size; x++)
                    out.add(new Cell3(x, y, z, kindAt3(size, controllerX, x, y, z)));
        return out;
    }
}
