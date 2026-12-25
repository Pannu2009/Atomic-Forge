package com.arzh.atomicforge.blockentity;
import com.arzh.atomicforge.block.AcceleratorComponentBlock;
import com.arzh.atomicforge.multiblock.ComponentKind;
import com.arzh.atomicforge.registry.ModRegistries;
import com.arzh.atomiccore.machine.AbstractComponentBlockEntity;
import com.arzh.atomiccore.machine.AbstractMachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
/**
 * Ring component/port. Holds no machine state; explicitly linked to its
 * controller at formation (persisted), never radius-scanned.
 */
public class AcceleratorComponentBlockEntity extends AbstractComponentBlockEntity {
    public AcceleratorComponentBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistries.COMPONENT_BE.get(), pos, state);
    }
    public ComponentKind kind() {
        return getBlockState().getBlock() instanceof AcceleratorComponentBlock b
            ? b.kind() : ComponentKind.COIL;
    }
    /** Explicit link only; overrides Core's nearby-scan fallback. */
    @Override @Nullable public AbstractMachineBlockEntity controller() {
        return linkedController();
    }
    @Nullable public AcceleratorControllerBlockEntity linkedController() {
        if (level == null || controllerPos == null) return null;
        // Never force-load the controller's chunk just to resolve a
        // link (capability queries, neighbour updates, GUI clicks):
        // an unloaded controller is simply unavailable until it loads,
        // and its persisted formed state is preserved meanwhile.
        if (!level.isLoaded(controllerPos)) return null;
        return level.getBlockEntity(controllerPos)
            instanceof AcceleratorControllerBlockEntity c ? c : null;
    }
    public void link(BlockPos controller) {
        if (!controller.equals(controllerPos)) { controllerPos = controller; setChanged(); }
    }
    public void unlink(BlockPos controller) {
        if (controller.equals(controllerPos)) { controllerPos = null; setChanged(); }
    }
}
