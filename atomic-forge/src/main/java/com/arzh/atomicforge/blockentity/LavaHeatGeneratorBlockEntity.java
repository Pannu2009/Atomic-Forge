package com.arzh.atomicforge.blockentity;
import com.arzh.atomicforge.machine.MachineKind;
import com.arzh.atomicforge.machine.Phase7Fluids;
import com.arzh.atomicforge.machine.Phase7Logic;
import com.arzh.atomicforge.registry.Phase7Registries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
/**
 * Lava -> FE (60 FE/t, 1 mB per 2 ticks = 120 FE/mB, so a bucket
 * is ~120k FE over 100 s). FE is pushed to neighbours and also
 * extractable. Waste heat scalds water from the aux tank into
 * the out tank at 10 mB/t while generating — optional, the
 * generator runs fine with both water tanks empty.
 * Lava is only consumed when the FE buffer has room for a full
 * tick of output, so a full buffer never burns lava for nothing.
 */
public class LavaHeatGeneratorBlockEntity
        extends SimpleMachineBlockEntity {
    private int cycleTicks = 0;
    public LavaHeatGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(Phase7Registries.LAVA_HEAT_GENERATOR_BE.get(), pos, state,
            MachineKind.LAVA_HEAT_GENERATOR);
    }
    @Override protected void machineTick(Level level, BlockPos pos,
            BlockState state) {
        rateDisplay = Phase7Logic.LAVA_FE_PER_TICK;
        pushEnergy(level, pos, Phase7Logic.LAVA_PUSH_FE_PER_TICK);
        if (tankIn.getFluidAmount() < Phase7Logic.LAVA_MB_PER_CYCLE) {
            status = Phase7Logic.Status.NO_INPUT;
            temperature.driftToAmbient(0.2);
            return;
        }
        if (energy.getMaxEnergyStored() - energy.getEnergyStored()
                < Phase7Logic.LAVA_FE_PER_TICK) {
            status = Phase7Logic.Status.OUTPUT_FULL;
            return;
        }
        // AtomicEnergyStorage.receiveEnergy is capped by maxReceive
        // (0 for a generator), so generation writes via set().
        energy.set(energy.getEnergyStored()
            + Phase7Logic.LAVA_FE_PER_TICK);
        temperature.heat(0.3);
        if (++cycleTicks >= Phase7Logic.LAVA_TICKS_PER_MB) {
            cycleTicks = 0;
            tankIn.drain(Phase7Logic.LAVA_MB_PER_CYCLE,
                IFluidHandler.FluidAction.EXECUTE);
        }
        scaldWater();
        status = Phase7Logic.Status.RUNNING;
        setChanged();
    }
    private void scaldWater() {
        Fluid scalding = Phase7Fluids.scaldingWater();
        if (scalding == null
                || tankAux.getFluidAmount() < Phase7Logic.SCALD_MB_PER_TICK)
            return;
        int filled = tankOut.fill(new FluidStack(scalding,
            Phase7Logic.SCALD_MB_PER_TICK),
            IFluidHandler.FluidAction.SIMULATE);
        if (filled < Phase7Logic.SCALD_MB_PER_TICK) return;
        tankAux.drain(Phase7Logic.SCALD_MB_PER_TICK,
            IFluidHandler.FluidAction.EXECUTE);
        tankOut.fill(new FluidStack(scalding,
            Phase7Logic.SCALD_MB_PER_TICK),
            IFluidHandler.FluidAction.EXECUTE);
    }
    @Override protected void saveExtra(CompoundTag t,
            HolderLookup.Provider p) {
        t.putInt("cycleTicks", cycleTicks);
    }
    @Override protected void loadExtra(CompoundTag t,
            HolderLookup.Provider p) {
        cycleTicks = t.getInt("cycleTicks");
    }
}
