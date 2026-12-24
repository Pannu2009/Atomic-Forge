package com.arzh.atomicforge.multiblock;
/** Supported accelerator footprints (complete outside dimensions). */
public enum AcceleratorSize {
    EXPERIMENTAL(7, 5), INDUSTRIAL(11, 7), ADVANCED(16, 9);
    private final int size;
    private final int height;
    AcceleratorSize(int size, int height) { this.size = size; this.height = height; }
    public int size() { return size; }
    /** Complete 3D height: 7x7x5 / 11x11x7 / 16x16x9. */
    public int height() { return height; }
    /** Layer index (0-based from floor) holding the controller. */
    public int controllerLayer() { return height / 2; }
    /** Controller x positions on the south edge; 16 accepts either centre cell. */
    public int[] controllerOffsets() {
        return size % 2 == 1 ? new int[]{(size - 1) / 2}
                             : new int[]{size / 2 - 1, size / 2};
    }
    public int perimeterCells() { return 4 * size - 4; }
    public int interiorCells() { int i = size - 2; return i * i; }
}
