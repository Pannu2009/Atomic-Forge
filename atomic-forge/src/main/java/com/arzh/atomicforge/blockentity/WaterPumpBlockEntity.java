package com.arzh.atomicforge.blockentity;
import com.arzh.atomicforge.machine.MachineKind;
import com.arzh.atomicforge.machine.Phase7Logic;
import com.arzh.atomicforge.registry.Phase7Registries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
/**
 * FE + an adjacent water source block (any side, source not
 * consumed — same infinite-source rule as vanilla) fills the
 * tank at 100 mB/t, then pushes into neighbouring fluid caps.
 * No FE is spent when the tank is full or no source is present.
 * TODO(integration): config for consuming sources / range /
 * requiring the intake side to face the water.
 */
public class WaterPumpBlockEntity extends SimpleMachineBlockEntity {
    public WaterPumpBlockEntity(BlockPos pos, BlockState state) {
        super(Phase7Registries.WATER_PUMP_BE.get(), pos, state,
            MachineKind.WATER_PUMP);
    }
    @Override protected void machineTick(Level level, BlockPos pos,
            BlockState state) {
        rateDisplay = Phase7Logic.PUMP_MB_PER_TICK;
        // Push first so a full tank still drains into the network.
        pushFluid(level, pos, tankIn,
            Phase7Logic.PUMP_PUSH_MB_PER_TICK);
        if (!hasWaterSource(level, pos)) {
            status = Phase7Logic.Status.NO_WATER_SOURCE;
            return;
        }
        int space = tankIn.getCapacity() - tankIn.getFluidAmount();
        if (space <= 0) {
            status = Phase7Logic.Status.OUTPUT_FULL;
            return;
        }
        if (energy.getEnergyStored() < Phase7Logic.PUMP_FE_PER_TICK) {
            status = Phase7Logic.Status.NO_ENERGY;
            return;
        }
        energy.consume(Phase7Logic.PUMP_FE_PER_TICK);
        tankIn.fill(new FluidStack(Fluids.WATER,
            Math.min(space, Phase7Logic.PUMP_MB_PER_TICK)),
            IFluidHandler.FluidAction.EXECUTE);
        status = Phase7Logic.Status.RUNNING;
        setChanged();
    }
    private boolean hasWaterSource(Level level, BlockPos pos) {
        for (Direction dir : Direction.values()) {
            FluidState fluid = level.getFluidState(pos.relative(dir));
            if (fluid.isSource() && fluid.getType() == Fluids.WATER)
                return true;
        }
        return false;
    }
}
