package com.arzh.atomicforge.client;
// Phase 7 snippet - NOT compiled. Copy into src/main/java/com/arzh/atomicforge/client/
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** Client-only hologram preview anchor. One preview at a time.
 *  anchor = world position of the CONTROLLER cell (layout y=1), exactly
 *  like AcceleratorControllerBlockEntity.worldPosition, so the renderer
 *  can reuse AcceleratorLayout.rotate() unchanged. */
public final class BlueprintPreviewState {
    private static ResourceKey<Level> dimension;
    private static int size;
    private static BlockPos anchor;
    private static Direction facing;

    /** @return true if preview is now on, false if toggled off. */
    public static boolean toggle(ResourceKey<Level> dim, int newSize,
            BlockPos newAnchor, Direction newFacing) {
        if (anchor != null && anchor.equals(newAnchor)
                && dim.equals(dimension) && size == newSize) {
            clear();
            return false;
        }
        dimension = dim; size = newSize;
        anchor = newAnchor.immutable(); facing = newFacing;
        return true;
    }
    public static void clear() { anchor = null; dimension = null; }
    public static boolean activeIn(Level level) {
        return anchor != null && level.dimension().equals(dimension);
    }
    public static int size() { return size; }
    public static BlockPos anchor() { return anchor; }
    public static Direction facing() { return facing; }
    private BlueprintPreviewState() {}
}
