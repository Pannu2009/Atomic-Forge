package com.arzh.atomicforge.blockentity;
import com.arzh.atomicforge.machine.MachineKind;
import com.arzh.atomicforge.machine.Phase7Fluids;
import com.arzh.atomicforge.machine.Phase7Logic;
import com.arzh.atomicforge.registry.Phase7Registries;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
/** FE + 1000 mB water -> 1000 mB cold_water over 100 ticks.
 *  Inputs are checked every tick and only moved on completion,
 *  so pausing/unloading can neither lose nor duplicate fluid. */
public class ChillerBlockEntity extends SimpleMachineBlockEntity {
    private String lastInputFluid="";
    public ChillerBlockEntity(BlockPos pos, BlockState state) {
        super(Phase7Registries.CHILLER_BE.get(), pos, state,
            MachineKind.CHILLER);
    }
    @Override protected void machineTick(Level level, BlockPos pos,
            BlockState state) {
        String fid=tankIn.getFluid().isEmpty()?"":net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(tankIn.getFluid().getFluid()).toString(); if(!fid.equals(lastInputFluid)){lastInputFluid=fid;progress=0;}
        boolean iceMode = Phase7Fluids.is(tankIn.getFluid(), Phase7Fluids.coldWater());
        int fe = iceMode ? Phase7Logic.CHILLER_ICE_FE_PER_TICK : Phase7Logic.CHILLER_FE_PER_TICK;
        int ticks = iceMode ? Phase7Logic.CHILLER_ICE_TICKS : Phase7Logic.CHILLER_TICKS;
        rateDisplay = fe;
        Fluid cold = iceMode ? Phase7Fluids.iceWater() : Phase7Fluids.coldWater();
        if (cold == null) {
            status = Phase7Logic.Status.MISSING_FLUID;
            return;
        }
        boolean inputReady = tankIn.getFluidAmount() >= Phase7Logic.CHILLER_MB;
        boolean outputFits = tankOut.fill(
            new FluidStack(cold, Phase7Logic.CHILLER_MB),
            IFluidHandler.FluidAction.SIMULATE) == Phase7Logic.CHILLER_MB;
        status = Phase7Logic.batchGate(inputReady,
            energy.getEnergyStored() >= fe,
            outputFits);
        if (status != Phase7Logic.Status.RUNNING) {
            temperature.driftToAmbient(0.05);
            return;
        }
        energy.consume(fe);
        temperature.cool(0.2); // display only, floor is -50 in base
        progressMax = ticks;
        if (++progress >= progressMax) {
            progress = 0;
            tankIn.drain(Phase7Logic.CHILLER_MB,
                IFluidHandler.FluidAction.EXECUTE);
            tankOut.fill(new FluidStack(cold, Phase7Logic.CHILLER_MB),
                IFluidHandler.FluidAction.EXECUTE);
        }
        setChanged();
    }
}
