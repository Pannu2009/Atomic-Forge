package com.arzh.atomicforge.blockentity;
import com.arzh.atomicforge.machine.MachineKind;
import com.arzh.atomicforge.machine.Phase7Fluids;
import com.arzh.atomicforge.machine.Phase7Logic;
import com.arzh.atomicforge.registry.Phase7Registries;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
/** Passive: 1000 mB cold_water + 1 crushed_ice -> 1000 mB
 *  ice_water over 200 ticks, no FE. Also just a big cold buffer:
 *  with no crushed ice it stores cold_water unchanged. */
public class CoolingTankBlockEntity extends SimpleMachineBlockEntity {
    private String lastInputFluid="";
    public CoolingTankBlockEntity(BlockPos pos, BlockState state) {
        super(Phase7Registries.COOLING_TANK_BE.get(), pos, state,
            MachineKind.COOLING_TANK);
    }
    @Override protected void machineTick(Level level, BlockPos pos,
            BlockState state) {
        String fid=tankIn.getFluid().isEmpty()?"":net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(tankIn.getFluid().getFluid()).toString(); if(!fid.equals(lastInputFluid)){lastInputFluid=fid;progress=0;}
        rateDisplay = 0;
        Fluid ice = Phase7Fluids.isWater(tankIn.getFluid()) ? Phase7Fluids.coldWater() : Phase7Fluids.iceWater();
        Item crushed = Phase7Fluids.crushedIce();
        if (ice == null || crushed == null) {
            status = Phase7Logic.Status.MISSING_FLUID;
            return;
        }
        ItemStack slot = inventory.getStackInSlot(SLOT_IN);
        boolean inputReady = tankIn.getFluidAmount() >= Phase7Logic.COOLING_MB
            && slot.is(crushed);
        boolean outputFits = tankOut.fill(
            new FluidStack(ice, Phase7Logic.COOLING_MB),
            IFluidHandler.FluidAction.SIMULATE) == Phase7Logic.COOLING_MB;
        status = Phase7Logic.batchGate(inputReady, true, outputFits);
        if (status != Phase7Logic.Status.RUNNING) {
            temperature.driftToAmbient(0.02);
            return;
        }
        temperature.cool(0.05);
        progressMax = Phase7Logic.COOLING_TICKS;
        if (++progress >= progressMax) {
            progress = 0;
            tankIn.drain(Phase7Logic.COOLING_MB,
                IFluidHandler.FluidAction.EXECUTE);
            tankOut.fill(new FluidStack(ice, Phase7Logic.COOLING_MB),
                IFluidHandler.FluidAction.EXECUTE);
            inventory.extractItem(SLOT_IN, 1, false);
        }
        setChanged();
    }
}
