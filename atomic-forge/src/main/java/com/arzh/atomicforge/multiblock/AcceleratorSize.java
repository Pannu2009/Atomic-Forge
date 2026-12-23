package com.arzh.atomicforge.multiblock;
/** Supported accelerator footprints (complete outside dimensions). */
public enum AcceleratorSize {
    EXPERIMENTAL(7), INDUSTRIAL(11), ADVANCED(16);
    private final int size;
    AcceleratorSize(int size) { this.size = size; }
    public int size() { return size; }
    /** Controller x positions on the south edge; 16 accepts either centre cell. */
    public int[] controllerOffsets() {
        return size % 2 == 1 ? new int[]{(size - 1) / 2}
                             : new int[]{size / 2 - 1, size / 2};
    }
    public int perimeterCells() { return 4 * size - 4; }
    public int interiorCells() { int i = size - 2; return i * i; }
}
