package com.arzh.atomicforge.multiblock;
/** Supported accelerator footprints (complete outside dimensions). */
public enum AcceleratorSize {
    EXPERIMENTAL(7, 5, 1), INDUSTRIAL(11, 7, 2), ADVANCED(16, 9, 3);
    private final int size;
    private final int height;
    private final int coilLayers;
    AcceleratorSize(int size, int height, int coilLayers) {
        this.size = size; this.height = height; this.coilLayers = coilLayers;
    }
    public int size() { return size; }
    /** Complete 3D height: 7x7x5 / 11x11x7 / 16x16x9. */
    public int height() { return height; }
    /** Layer index (0-based from floor) holding the controller. */
    public int controllerLayer() { return 1; }
    /** Coil/port ring layers directly above the frame floor: 1/2/3. */
    public int coilLayers() { return coilLayers; }
    /** Controller x positions on the south edge; 16 accepts either centre cell. */
    public int[] controllerOffsets() {
        return size % 2 == 1 ? new int[]{(size - 1) / 2}
                             : new int[]{size / 2 - 1, size / 2};
    }
    public int perimeterCells() { return 4 * size - 4; }
    public int interiorCells() { int i = size - 2; return i * i; }
}
