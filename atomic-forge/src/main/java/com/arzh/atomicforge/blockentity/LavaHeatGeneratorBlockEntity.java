package com.arzh.atomicforge.blockentity;
import com.arzh.atomicforge.machine.MachineKind;
import com.arzh.atomicforge.machine.Phase7Fluids;
import com.arzh.atomicforge.machine.Phase7Logic;
import com.arzh.atomicforge.registry.Phase7Registries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
/**
 * Lava -> FE, two stacking modes (rates in Phase7Logic, and the
 * GUI rate line shows their current total):
 *  - Passive: each adjacent lava SOURCE block (any of the 6
 *    sides; flowing lava does not count) gives 10 FE/t and is
 *    never consumed — 10-60 FE/t for 1-6 sides, Mekanism-style.
 *  - Tank: lava in the input tank burns at 100 FE/t, 1 mB per
 *    2 ticks = 200 FE/mB, so a bucket is 200,000 FE over 100 s.
 * Together that is 110-160 FE/t. FE is pushed to neighbours and
 * also extractable. Waste heat scalds water from the aux tank
 * into the out tank at 10 mB/t while generating in either mode
 * — optional, the generator runs fine with both water tanks
 * empty. Tank lava is only consumed when the FE buffer has
 * room for a full tick of total output, so a full buffer never
 * burns lava (or generates passive FE) for nothing.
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
        boolean tankMode = tankIn.getFluidAmount()
            >= Phase7Logic.LAVA_MB_PER_CYCLE;
        int fePerTick = Phase7Logic.lavaFePerTick(
            countAdjacentLavaSources(level, pos), tankMode);
        // GUI shows the real current total: passive sides, plus
        // tank mode while tank lava is present, 0 with neither.
        rateDisplay = fePerTick;
        pushEnergy(level, pos, Phase7Logic.LAVA_PUSH_FE_PER_TICK);
        if (fePerTick <= 0) {
            status = Phase7Logic.Status.NO_INPUT;
            temperature.driftToAmbient(0.2);
            return;
        }
        if (energy.getMaxEnergyStored() - energy.getEnergyStored()
                < fePerTick) {
            status = Phase7Logic.Status.OUTPUT_FULL;
            return;
        }
        // AtomicEnergyStorage.receiveEnergy is capped by maxReceive
        // (0 for a generator), so generation writes via set().
        energy.set(energy.getEnergyStored() + fePerTick);
        temperature.heat(0.3);
        // Only tank mode consumes, and only on its cycle; passive
        // adjacent sources are never drained or removed.
        if (tankMode
                && ++cycleTicks >= Phase7Logic.LAVA_TICKS_PER_MB) {
            cycleTicks = 0;
            tankIn.drain(Phase7Logic.LAVA_MB_PER_CYCLE,
                IFluidHandler.FluidAction.EXECUTE);
        }
        scaldWater();
        status = Phase7Logic.Status.RUNNING;
        setChanged();
    }
    /** Adjacent lava source blocks, 0-6. Flowing lava and
     *  unloaded neighbours do not count (and are not loaded). */
    private int countAdjacentLavaSources(Level level, BlockPos pos) {
        int sides = 0;
        for (Direction dir : Direction.values()) {
            BlockPos neighbour = pos.relative(dir);
            if (!level.isLoaded(neighbour)) continue;
            FluidState fluid = level.getFluidState(neighbour);
            if (fluid.isSource() && fluid.getType() == Fluids.LAVA)
                sides++;
        }
        return sides;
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
        cycleTicks = Math.max(0, Math.min(
            Phase7Logic.LAVA_TICKS_PER_MB - 1, t.getInt("cycleTicks")));
    }
}
