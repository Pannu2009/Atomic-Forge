package com.arzh.atomicforge.machine;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
/**
 * Direction-restricted capability views over the controller's shared state.
 * Every view re-checks {@code active} (structure formed) on each transfer,
 * so a handler cached by a pipe before the structure broke can never move
 * anything afterwards (audit B1). Every real transfer runs {@code onChange}
 * so the controller marks itself dirty and the change is saved (audit B5).
 */
public final class PortHandlers {
    private PortHandlers() {}
    /**
     * Item Input Port view of slots [0,2): insert valid ingredients only,
     * but extraction is allowed so a jammed/wrong stack can be pulled back
     * out instead of locking the machine forever.
     */
    public static IItemHandler inputPort(ItemStackHandler inv,
            Predicate<ItemStack> valid, Runnable onChange, BooleanSupplier active) {
        return new IItemHandler() {
            public int getSlots() { return 2; }
            public ItemStack getStackInSlot(int s) { return inv.getStackInSlot(s); }
            public ItemStack insertItem(int s, ItemStack stack, boolean sim) {
                if (!active.getAsBoolean() || !valid.test(stack)) return stack;
                ItemStack left = inv.insertItem(s, stack, sim);
                if (!sim && left.getCount() != stack.getCount()) onChange.run();
                return left;
            }
            public ItemStack extractItem(int s, int amount, boolean sim) {
                if (!active.getAsBoolean()) return ItemStack.EMPTY;
                ItemStack out = inv.extractItem(s, amount, sim);
                if (!sim && !out.isEmpty()) onChange.run();
                return out;
            }
            public int getSlotLimit(int s) { return inv.getSlotLimit(s); }
            public boolean isItemValid(int s, ItemStack stack) {
                return active.getAsBoolean() && valid.test(stack)
                    && inv.isItemValid(s, stack);
            }
        };
    }
    /** Extract-only view of output slots [2,4) (Item Output Port). */
    public static IItemHandler extractOnly(ItemStackHandler inv,
            Runnable onChange, BooleanSupplier active) {
        return new IItemHandler() {
            public int getSlots() { return 2; }
            public ItemStack getStackInSlot(int s) { return inv.getStackInSlot(2 + s); }
            public ItemStack insertItem(int s, ItemStack stack, boolean sim) { return stack; }
            public ItemStack extractItem(int s, int amount, boolean sim) {
                if (!active.getAsBoolean()) return ItemStack.EMPTY;
                ItemStack out = inv.extractItem(2 + s, amount, sim);
                if (!sim && !out.isEmpty()) onChange.run();
                return out;
            }
            public int getSlotLimit(int s) { return inv.getSlotLimit(2 + s); }
            public boolean isItemValid(int s, ItemStack stack) { return false; }
        };
    }
    /**
     * Controller item capability (audit B6): same directions as the ports,
     * never the raw inventory. Insert valid ingredients into slots 0-1,
     * extract finished products from slots 2-3, nothing else.
     */
    public static IItemHandler controllerItems(ItemStackHandler inv,
            Predicate<ItemStack> valid, Runnable onChange, BooleanSupplier active) {
        return new IItemHandler() {
            public int getSlots() { return 4; }
            public ItemStack getStackInSlot(int s) { return inv.getStackInSlot(s); }
            public ItemStack insertItem(int s, ItemStack stack, boolean sim) {
                if (!active.getAsBoolean() || s >= 2 || !valid.test(stack)) return stack;
                ItemStack left = inv.insertItem(s, stack, sim);
                if (!sim && left.getCount() != stack.getCount()) onChange.run();
                return left;
            }
            public ItemStack extractItem(int s, int amount, boolean sim) {
                if (!active.getAsBoolean() || s < 2) return ItemStack.EMPTY;
                ItemStack out = inv.extractItem(s, amount, sim);
                if (!sim && !out.isEmpty()) onChange.run();
                return out;
            }
            public int getSlotLimit(int s) { return inv.getSlotLimit(s); }
            public boolean isItemValid(int s, ItemStack stack) {
                return active.getAsBoolean() && s < 2 && valid.test(stack)
                    && inv.isItemValid(s, stack);
            }
        };
    }
    /** Fill-only fluid view (fluid input port). */
    public static IFluidHandler fillOnly(IFluidHandler tank,
            Runnable onChange, BooleanSupplier active) {
        return new IFluidHandler() {
            public int getTanks() { return tank.getTanks(); }
            public FluidStack getFluidInTank(int t) { return tank.getFluidInTank(t); }
            public int getTankCapacity(int t) { return tank.getTankCapacity(t); }
            public boolean isFluidValid(int t, FluidStack s) {
                return active.getAsBoolean() && tank.isFluidValid(t, s);
            }
            public int fill(FluidStack s, FluidAction a) {
                if (!active.getAsBoolean()) return 0;
                int filled = tank.fill(s, a);
                if (a.execute() && filled > 0) onChange.run();
                return filled;
            }
            public FluidStack drain(FluidStack s, FluidAction a) { return FluidStack.EMPTY; }
            public FluidStack drain(int max, FluidAction a) { return FluidStack.EMPTY; }
        };
    }
    /** Drain-only fluid view (fluid output port). */
    public static IFluidHandler drainOnly(IFluidHandler tank,
            Runnable onChange, BooleanSupplier active) {
        return new IFluidHandler() {
            public int getTanks() { return tank.getTanks(); }
            public FluidStack getFluidInTank(int t) { return tank.getFluidInTank(t); }
            public int getTankCapacity(int t) { return tank.getTankCapacity(t); }
            public boolean isFluidValid(int t, FluidStack s) { return false; }
            public int fill(FluidStack s, FluidAction a) { return 0; }
            public FluidStack drain(FluidStack s, FluidAction a) {
                if (!active.getAsBoolean()) return FluidStack.EMPTY;
                FluidStack out = tank.drain(s, a);
                if (a.execute() && !out.isEmpty()) onChange.run();
                return out;
            }
            public FluidStack drain(int max, FluidAction a) {
                if (!active.getAsBoolean()) return FluidStack.EMPTY;
                FluidStack out = tank.drain(max, a);
                if (a.execute() && !out.isEmpty()) onChange.run();
                return out;
            }
        };
    }
    /**
     * Controller fluid capability (audit B6): fill goes to the input tank,
     * drain comes from the output tank. A pipe on the controller can never
     * drain ingredients or fill the output.
     */
    public static IFluidHandler controllerFluids(IFluidHandler in, IFluidHandler out,
            Runnable onChange, BooleanSupplier active) {
        return new IFluidHandler() {
            public int getTanks() { return 2; }
            public FluidStack getFluidInTank(int t) {
                return (t == 0 ? in : out).getFluidInTank(0);
            }
            public int getTankCapacity(int t) {
                return (t == 0 ? in : out).getTankCapacity(0);
            }
            public boolean isFluidValid(int t, FluidStack s) {
                return t == 0 && active.getAsBoolean() && in.isFluidValid(0, s);
            }
            public int fill(FluidStack s, FluidAction a) {
                if (!active.getAsBoolean()) return 0;
                int filled = in.fill(s, a);
                if (a.execute() && filled > 0) onChange.run();
                return filled;
            }
            public FluidStack drain(FluidStack s, FluidAction a) {
                if (!active.getAsBoolean()) return FluidStack.EMPTY;
                FluidStack drained = out.drain(s, a);
                if (a.execute() && !drained.isEmpty()) onChange.run();
                return drained;
            }
            public FluidStack drain(int max, FluidAction a) {
                if (!active.getAsBoolean()) return FluidStack.EMPTY;
                FluidStack drained = out.drain(max, a);
                if (a.execute() && !drained.isEmpty()) onChange.run();
                return drained;
            }
        };
    }
    /** Receive-only energy view (energy port / controller feeds the buffer). */
    public static IEnergyStorage receiveOnly(IEnergyStorage energy,
            Runnable onChange, BooleanSupplier active) {
        return new IEnergyStorage() {
            public int receiveEnergy(int max, boolean sim) {
                if (!active.getAsBoolean()) return 0;
                int received = energy.receiveEnergy(max, sim);
                if (!sim && received > 0) onChange.run();
                return received;
            }
            public int extractEnergy(int max, boolean sim) { return 0; }
            public int getEnergyStored() { return energy.getEnergyStored(); }
            public int getMaxEnergyStored() { return energy.getMaxEnergyStored(); }
            public boolean canExtract() { return false; }
            public boolean canReceive() {
                return active.getAsBoolean() && energy.canReceive();
            }
        };
    }
}
