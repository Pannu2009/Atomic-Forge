package com.arzh.atomicforge.blockentity;
import com.arzh.atomicforge.advancement.AtomicForgeAdvancements;
import com.arzh.atomicforge.machine.MachineKind;
import com.arzh.atomicforge.machine.Phase7Fluids;
import com.arzh.atomicforge.machine.Phase7Logic;
import com.arzh.atomicforge.registry.Phase7Registries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
/**
 * Fuel heat boils water (10 mB/t at >=100 C) or scalding_water
 * (20 mB/t at >=80 C) into steam 1:1. Scalding removes 0.25x
 * the heat per mB (Phase7Logic.boilerHeatFraction), so at twice
 * the mB/t it cools 0.25 C/t against water's 0.5 C/t. Fuel burns down
 * only while there is something to boil or heat to raise; with
 * an empty input tank the fire is banked (burn time kept).
 * Dry-boil safety: no input -> no steam, temperature drifts
 * down, nothing explodes (draft decision, see INTEGRATION.md).
 */
public class BoilerBlockEntity extends SimpleMachineBlockEntity {
    private int burnTicksLeft = 0;
    private long lastSteamAdvancementTick = -1000;
    public BoilerBlockEntity(BlockPos pos, BlockState state) {
        super(Phase7Registries.BOILER_BE.get(), pos, state,
            MachineKind.BOILER);
    }
    @Override protected void machineTick(Level level, BlockPos pos,
            BlockState state) {
        Fluid steam = Phase7Fluids.steam();
        if (steam == null) {
            status = Phase7Logic.Status.MISSING_FLUID;
            return;
        }
        boolean scalding = Phase7Fluids.is(tankIn.getFluid(),
            Phase7Fluids.scaldingWater());
        int mbPerTick = scalding
            ? Phase7Logic.BOILER_SCALDING_MB_PER_TICK
            : Phase7Logic.BOILER_WATER_MB_PER_TICK;
        double minTemp = scalding
            ? Phase7Logic.BOILER_MIN_TEMP_SCALDING
            : Phase7Logic.BOILER_MIN_TEMP_WATER;
        rateDisplay = mbPerTick * Phase7Logic.BOILER_STEAM_PER_MB;
        progressMax = 100;
        progress = (int) Math.min(100,
            temperature.current() * 100 / minTemp);
        if (tankIn.getFluidAmount() < mbPerTick) {
            status = Phase7Logic.Status.NO_INPUT;
            temperature.driftToAmbient(0.1);
            return;
        }
        int steamOut = mbPerTick * Phase7Logic.BOILER_STEAM_PER_MB;
        if (tankOut.fill(new FluidStack(steam, steamOut),
                IFluidHandler.FluidAction.SIMULATE) < steamOut) {
            status = Phase7Logic.Status.OUTPUT_FULL;
            temperature.driftToAmbient(0.05);
            return;
        }
        if (burnTicksLeft <= 0) {
            ItemStack fuel = inventory.getStackInSlot(SLOT_IN);
            int ticks = Phase7Logic.fuelTicks(fuel);
            if (ticks <= 0) {
                status = temperature.current() >= minTemp
                    ? Phase7Logic.Status.NO_FUEL
                    : Phase7Logic.Status.HEATING;
                temperature.driftToAmbient(0.1);
                // Still boil on stored heat below.
                if (temperature.current() < minTemp) return;
            } else if (temperature.current() < 150) {
                burnTicksLeft = ticks;
                var remainder = fuel.getCraftingRemainingItem();
                inventory.extractItem(SLOT_IN, 1, false);
                if(!remainder.isEmpty()){var left=inventory.insertItem(SLOT_IN,remainder,false); if(!left.isEmpty()&&level!=null) net.minecraft.world.Containers.dropItemStack(level,pos.getX()+0.5,pos.getY()+0.5,pos.getZ()+0.5,left);}
            }
        }
        if (burnTicksLeft > 0) {
            burnTicksLeft--;
            temperature.heat(0.5);
        }
        if (temperature.current() < minTemp) {
            status = Phase7Logic.Status.HEATING;
            setChanged();
            return;
        }
        temperature.cool(Phase7Logic.boilerCoolPerTick(scalding));
        tankIn.drain(mbPerTick, IFluidHandler.FluidAction.EXECUTE);
        tankOut.fill(new FluidStack(steam, steamOut),
            IFluidHandler.FluidAction.EXECUTE);
        // Steam Age: actual steam just came out of this boiler. Credit
        // nearby players, throttled to once per 5 s (award is a no-op
        // once earned). Server tick only: machineTick is wired as the
        // server ticker, and the ServerLevel check makes that explicit.
        if (level instanceof ServerLevel serverLevel
                && level.getGameTime() - lastSteamAdvancementTick >= 100) {
            lastSteamAdvancementTick = level.getGameTime();
            AtomicForgeAdvancements.grantNearby(serverLevel, pos,
                AtomicForgeAdvancements.STEAM_AGE);
        }
        status = Phase7Logic.Status.RUNNING;
        setChanged();
    }
    @Override protected void saveExtra(CompoundTag t,
            HolderLookup.Provider p) {
        t.putInt("burnTicksLeft", burnTicksLeft);
    }
    @Override protected void loadExtra(CompoundTag t,
            HolderLookup.Provider p) {
        if(t.contains("burnTicksLeft"))burnTicksLeft=Math.max(0,Math.min(200000,t.getInt("burnTicksLeft")));
    }
}
