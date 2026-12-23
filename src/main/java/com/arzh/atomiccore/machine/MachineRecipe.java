package com.arzh.atomiccore.machine;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import java.util.List;
/**
 * Reusable machine recipe. Inputs are consumed once when processing
 * starts; pausing (conditions lost) never re-consumes them.
 */
public record MachineRecipe(String id, List<ItemStack> itemInputs, List<ItemStack> itemOutputs,
        FluidStack fluidInput, FluidStack fluidOutput, int energyPerTick,
        double minPressure, double minTemp, double maxTemp, int durationTicks) {
    public MachineRecipe{
        itemInputs=List.copyOf(itemInputs); itemOutputs=List.copyOf(itemOutputs);
        if(durationTicks<1)throw new IllegalArgumentException("duration>=1");
    }
    public boolean conditionsMet(MachineState s){
        return s.energy.getEnergyStored()>=energyPerTick
            && s.pressure.meets(minPressure)
            && s.temperature.within(minTemp,maxTemp);
    }
}
