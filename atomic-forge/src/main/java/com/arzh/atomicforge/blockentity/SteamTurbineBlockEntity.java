package com.arzh.atomicforge.blockentity;
import com.arzh.atomicforge.machine.MachineKind;
import com.arzh.atomicforge.machine.Phase7Logic;
import com.arzh.atomicforge.registry.Phase7Registries;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
/** Steam -> FE + condensed water. 50 mB/t max, 20 FE/mB. */
public class SteamTurbineBlockEntity extends SimpleMachineBlockEntity {
 public SteamTurbineBlockEntity(BlockPos pos,BlockState state){super(Phase7Registries.STEAM_TURBINE_BE.get(),pos,state,MachineKind.STEAM_TURBINE);}
 @Override protected void machineTick(Level level,BlockPos pos,BlockState state){
  rateDisplay=Phase7Logic.TURBINE_FE_PER_MB;
  int mb=Math.min(Phase7Logic.TURBINE_MB_PER_TICK,tankIn.getFluidAmount());
  mb=Math.min(mb,(energy.getMaxEnergyStored()-energy.getEnergyStored())/Phase7Logic.TURBINE_FE_PER_MB);
  mb=Math.min(mb,tankOut.getCapacity()-tankOut.getFluidAmount());
  if(mb<=0){status=tankIn.isEmpty()?Phase7Logic.Status.NO_INPUT:Phase7Logic.Status.OUTPUT_FULL;pushEnergy(level,pos,Phase7Logic.TURBINE_PUSH_FE_PER_TICK);return;}
  tankIn.drain(mb,IFluidHandler.FluidAction.EXECUTE);
  tankOut.fill(new FluidStack(Fluids.WATER,mb),IFluidHandler.FluidAction.EXECUTE);
  energy.receiveEnergy(mb*Phase7Logic.TURBINE_FE_PER_MB,false);
  temperature.heat(0.1); status=Phase7Logic.Status.RUNNING; setChanged();
  pushEnergy(level,pos,Phase7Logic.TURBINE_PUSH_FE_PER_TICK);
 }
}
