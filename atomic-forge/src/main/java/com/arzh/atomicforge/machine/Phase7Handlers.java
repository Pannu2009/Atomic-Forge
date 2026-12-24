package com.arzh.atomicforge.machine;
import java.util.function.Predicate;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
/**
 * Capability views PortHandlers does not already cover. Same audit
 * rules as PortHandlers: every real transfer runs onChange so the
 * block entity marks itself dirty, and views never expose the raw
 * inventory/tank. Single-block machines are always "formed", so
 * there is no active supplier; receive/fill/drain-only views are
 * reused from PortHandlers with () -> true at the call site.
 */
public final class Phase7Handlers {
    private Phase7Handlers() {}
    /** Extract-only energy view (lava heat generator output). */
    public static IEnergyStorage extractOnly(IEnergyStorage energy,
            Runnable onChange) {
        return new IEnergyStorage() {
            public int receiveEnergy(int max, boolean sim) { return 0; }
            public int extractEnergy(int max, boolean sim) {
                int out = energy.extractEnergy(max, sim);
                if (!sim && out > 0) onChange.run();
                return out;
            }
            public int getEnergyStored() { return energy.getEnergyStored(); }
            public int getMaxEnergyStored() {
                return energy.getMaxEnergyStored();
            }
            public boolean canExtract() { return energy.canExtract(); }
            public boolean canReceive() { return false; }
        };
    }
    /** Fill + drain view of one tank (cooling tank storage, pipe). */
    public static IFluidHandler bothWays(IFluidHandler tank,
            Runnable onChange) {
        return new IFluidHandler() {
            public int getTanks() { return tank.getTanks(); }
            public FluidStack getFluidInTank(int t) { return t<0||t>=tank.getTanks()?FluidStack.EMPTY:tank.getFluidInTank(t); }
            public int getTankCapacity(int t) { return t<0||t>=tank.getTanks()?0:tank.getTankCapacity(t); }
            public boolean isFluidValid(int t, FluidStack s) { return t>=0&&t<tank.getTanks()&&tank.isFluidValid(t,s); }
            public int fill(FluidStack s, FluidAction a) {
                int filled = tank.fill(s, a);
                if (a.execute() && filled > 0) onChange.run();
                return filled;
            }
            public FluidStack drain(FluidStack s, FluidAction a) {
                FluidStack out = tank.drain(s, a);
                if (a.execute() && !out.isEmpty()) onChange.run();
                return out;
            }
            public FluidStack drain(int max, FluidAction a) {
                FluidStack out = tank.drain(max, a);
                if (a.execute() && !out.isEmpty()) onChange.run();
                return out;
            }
        };
    }
    /**
     * Two-tank view: fill goes to tank 0 (in), drain comes from
     * tank 1 (out). Same contract as PortHandlers.controllerFluids
     * without the formed check; kept here so Phase 7 registration
     * reads in one place. Lava heat generator uses the 3-tank form.
     */
    public static IFluidHandler inOut(IFluidHandler in, IFluidHandler out,
            Runnable onChange) {
        return new IFluidHandler() {
            public int getTanks() { return 2; }
            public FluidStack getFluidInTank(int t) {
                return t==0?in.getFluidInTank(0):t==1?out.getFluidInTank(0):FluidStack.EMPTY;
            }
            public int getTankCapacity(int t) {
                return t==0?in.getTankCapacity(0):t==1?out.getTankCapacity(0):0;
            }
            public boolean isFluidValid(int t, FluidStack s) {
                return t == 0 && in.isFluidValid(0, s);
            }
            public int fill(FluidStack s, FluidAction a) {
                int filled = in.fill(s, a);
                if (a.execute() && filled > 0) onChange.run();
                return filled;
            }
            public FluidStack drain(FluidStack s, FluidAction a) {
                FluidStack drained = out.drain(s, a);
                if (a.execute() && !drained.isEmpty()) onChange.run();
                return drained;
            }
            public FluidStack drain(int max, FluidAction a) {
                FluidStack drained = out.drain(max, a);
                if (a.execute() && !drained.isEmpty()) onChange.run();
                return drained;
            }
        };
    }
    /**
     * Item view for slot 0 = input (insert valid only, extract back
     * out allowed so a jam can be cleared), slot 1 = output
     * (extract only). Kinds without an output slot expose 1 slot.
     */
    public static IItemHandler machineItems(ItemStackHandler inv,
            Predicate<ItemStack> valid, boolean hasOutput,
            Runnable onChange) {
        return new IItemHandler() {
            public int getSlots() { return hasOutput ? 2 : 1; }
            public ItemStack getStackInSlot(int s) { return s<0||s>=getSlots()?ItemStack.EMPTY:inv.getStackInSlot(s).copy(); }
            public ItemStack insertItem(int s, ItemStack stack,
                    boolean sim) {
                if (s != 0 || !valid.test(stack)) return stack;
                ItemStack left = inv.insertItem(s, stack, sim);
                if (!sim && left.getCount() != stack.getCount())
                    onChange.run();
                return left;
            }
            public ItemStack extractItem(int s, int amount, boolean sim) { if(s<0||s>=getSlots()||amount<=0)return ItemStack.EMPTY;
                ItemStack out = inv.extractItem(s, amount, sim);
                if (!sim && !out.isEmpty()) onChange.run();
                return out;
            }
            public int getSlotLimit(int s) { return s<0||s>=getSlots()?0:inv.getSlotLimit(s); }
            public boolean isItemValid(int s, ItemStack stack) {
                return s == 0 && valid.test(stack)
                    && inv.isItemValid(s, stack);
            }
        };
    }
}
