package com.arzh.atomicforge.blockentity;
import com.arzh.atomicforge.multiblock.AcceleratorMultiblock;
import com.arzh.atomicforge.registry.ModRegistries;
import com.arzh.atomiccore.machine.AbstractMachineBlockEntity;
import com.arzh.atomiccore.machine.MachineState;
import com.arzh.atomiccore.multiblock.MultiblockDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
/** Controller BE on Atomic Core: shared state, revalidation, change-only sync. */
public class AcceleratorControllerBlockEntity extends AbstractMachineBlockEntity {
    public AcceleratorControllerBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistries.CONTROLLER_BE.get(), pos, state,
            new MachineState(100_000, 10_000, 100.0, 500.0), 4);
    }
    @Override public MultiblockDefinition definition() {
        return AcceleratorMultiblock.PLACEHOLDER;
    }
    @Override protected void machineTick() {
        // Phase 1: no processing yet. Accelerator logic lands in a later phase.
    }
}
