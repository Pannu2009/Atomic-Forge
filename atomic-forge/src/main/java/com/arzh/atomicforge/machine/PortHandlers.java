package com.arzh.atomicforge.machine;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
/** Direction-restricted capability views over the controller's shared state. */
public final class PortHandlers {
    private PortHandlers() {}
    /** Insert-only view of inventory slots [from,to), valid items only. */
    public static IItemHandler insertOnly(ItemStackHandler inv, int from, int to,
            java.util.function.Predicate<ItemStack> valid) {
        return new IItemHandler() {
            public int getSlots() { return to - from; }
            public ItemStack getStackInSlot(int s) { return inv.getStackInSlot(from + s); }
            public ItemStack insertItem(int s, ItemStack stack, boolean sim) {
                if (!valid.test(stack)) return stack;
                return inv.insertItem(from + s, stack, sim);
            }
            public ItemStack extractItem(int s, int amount, boolean sim) {
                return ItemStack.EMPTY;
            }
            public int getSlotLimit(int s) { return inv.getSlotLimit(from + s); }
            public boolean isItemValid(int s, ItemStack stack) {
                return valid.test(stack) && inv.isItemValid(from + s, stack);
            }
        };
    }
    /** Extract-only view of inventory slots [from,to). */
    public static IItemHandler extractOnly(ItemStackHandler inv, int from, int to) {
        return new IItemHandler() {
            public int getSlots() { return to - from; }
            public ItemStack getStackInSlot(int s) { return inv.getStackInSlot(from + s); }
            public ItemStack insertItem(int s, ItemStack stack, boolean sim) { return stack; }
            public ItemStack extractItem(int s, int amount, boolean sim) {
                return inv.extractItem(from + s, amount, sim);
            }
            public int getSlotLimit(int s) { return inv.getSlotLimit(from + s); }
            public boolean isItemValid(int s, ItemStack stack) { return false; }
        };
    }
    /** Fill-only fluid view (fluid input port). */
    public static IFluidHandler fillOnly(IFluidHandler tank) {
        return new IFluidHandler() {
            public int getTanks() { return tank.getTanks(); }
            public FluidStack getFluidInTank(int t) { return tank.getFluidInTank(t); }
            public int getTankCapacity(int t) { return tank.getTankCapacity(t); }
            public boolean isFluidValid(int t, FluidStack s) { return tank.isFluidValid(t, s); }
            public int fill(FluidStack s, FluidAction a) { return tank.fill(s, a); }
            public FluidStack drain(FluidStack s, FluidAction a) { return FluidStack.EMPTY; }
            public FluidStack drain(int max, FluidAction a) { return FluidStack.EMPTY; }
        };
    }
    /** Drain-only fluid view (fluid output port). */
    public static IFluidHandler drainOnly(IFluidHandler tank) {
        return new IFluidHandler() {
            public int getTanks() { return tank.getTanks(); }
            public FluidStack getFluidInTank(int t) { return tank.getFluidInTank(t); }
            public int getTankCapacity(int t) { return tank.getTankCapacity(t); }
            public boolean isFluidValid(int t, FluidStack s) { return false; }
            public int fill(FluidStack s, FluidAction a) { return 0; }
            public FluidStack drain(FluidStack s, FluidAction a) { return tank.drain(s, a); }
            public FluidStack drain(int max, FluidAction a) { return tank.drain(max, a); }
        };
    }
    /** Receive-only energy view (energy port feeds the shared buffer). */
    public static IEnergyStorage receiveOnly(IEnergyStorage energy) {
        return new IEnergyStorage() {
            public int receiveEnergy(int max, boolean sim) {
                return energy.receiveEnergy(max, sim);
            }
            public int extractEnergy(int max, boolean sim) { return 0; }
            public int getEnergyStored() { return energy.getEnergyStored(); }
            public int getMaxEnergyStored() { return energy.getMaxEnergyStored(); }
            public boolean canExtract() { return false; }
            public boolean canReceive() { return energy.canReceive(); }
        };
    }
}
