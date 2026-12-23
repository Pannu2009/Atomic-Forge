package com.arzh.atomiccore.machine;
import com.arzh.atomiccore.api.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import java.util.function.Predicate;
import net.neoforged.neoforge.fluids.FluidStack;
/**
 * Authoritative shared machine state, owned by the controller.
 * Components/ports delegate to this single instance.
 */
public class MachineState {
    public final AtomicEnergyStorage energy;
    public final FluidTank inputTank, outputTank;
    public final PressureState pressure;
    public final TemperatureState temperature;
    public MachineStatus status=MachineStatus.UNFORMED;
    public boolean formed=false;
    public MachineState(int energyCap,int tankCap,double maxPressure,double maxTemp){
        this(energyCap,tankCap,maxPressure,maxTemp,s->true,s->true);
    }
    public MachineState(int energyCap,int tankCap,double maxPressure,double maxTemp,
                        Predicate<FluidStack> inFilter,Predicate<FluidStack> outFilter){
        energy=new AtomicEnergyStorage(energyCap,energyCap,energyCap);
        inputTank=new FluidTank(tankCap,inFilter);
        outputTank=new FluidTank(tankCap,outFilter);
        pressure=new PressureState(0,maxPressure,maxPressure*0.6);
        temperature=new TemperatureState(-50,maxTemp,20,maxTemp*0.9);
    }
    public CompoundTag save(HolderLookup.Provider p){
        CompoundTag t=new CompoundTag();
        t.putInt("energy",energy.getEnergyStored());
        t.put("inTank",inputTank.writeToNBT(p,new CompoundTag()));
        t.put("outTank",outputTank.writeToNBT(p,new CompoundTag()));
        t.putDouble("pressure",pressure.current()); t.putDouble("pressureTarget",pressure.target());
        t.putDouble("temperature",temperature.current());
        t.putBoolean("formed",formed); t.putString("status",status.name());
        return t;
    }
    public void load(CompoundTag t,HolderLookup.Provider p){
        energy.set(t.getInt("energy"));
        if(t.contains("inTank"))inputTank.readFromNBT(p,t.getCompound("inTank"));
        if(t.contains("outTank"))outputTank.readFromNBT(p,t.getCompound("outTank"));
        pressure.set(t.getDouble("pressure")); pressure.setTarget(t.getDouble("pressureTarget"));
        temperature.set(t.getDouble("temperature"));
        formed=t.getBoolean("formed");
        try{status=MachineStatus.valueOf(t.getString("status"));}catch(Exception e){status=MachineStatus.IDLE;}
    }
    /** Cheap change hash for efficient sync (send only when changed). */
    public int syncHash(){
        int h=energy.getEnergyStored();
        h=31*h+inputTank.getFluidAmount(); h=31*h+outputTank.getFluidAmount();
        h=31*h+(int)(pressure.current()*10); h=31*h+(int)(temperature.current()*10);
        h=31*h+(formed?1:0); h=31*h+status.ordinal();
        return h;
    }
}
