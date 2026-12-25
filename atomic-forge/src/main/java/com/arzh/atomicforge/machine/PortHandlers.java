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
     * out instead of locking the machine forever. Extraction also stays
     * open during processing: consumed inputs live in the recipe
     * snapshot, so the remainder is extra and removable (the controller
     * passes a never-locked predicate; {@code locked} remains for API
     * compatibility).
     */
    public static IItemHandler inputPort(ItemStackHandler inv,
            Predicate<ItemStack> valid, Runnable onChange, BooleanSupplier active) { return inputPort(inv,valid,onChange,active,s->false); }
    public static IItemHandler inputPort(ItemStackHandler inv,
            Predicate<ItemStack> valid, Runnable onChange, BooleanSupplier active, Predicate<ItemStack> locked) {
        return new IItemHandler() {
            public int getSlots() { return 2; }
            public ItemStack getStackInSlot(int s) { return s<0||s>=2?ItemStack.EMPTY:inv.getStackInSlot(s).copy(); }
            public ItemStack insertItem(int s, ItemStack stack, boolean sim) {
                if (s<0||s>=2||!active.getAsBoolean() || !valid.test(stack)) return stack;
                ItemStack left = inv.insertItem(s, stack, sim);
                if (!sim && left.getCount() != stack.getCount()) onChange.run();
                return left;
            }
            public ItemStack extractItem(int s, int amount, boolean sim) {
                if (s<0||s>=2||amount<=0||!active.getAsBoolean()||locked.test(inv.getStackInSlot(s))) return ItemStack.EMPTY;
                ItemStack out = inv.extractItem(s, amount, sim);
                if (!sim && !out.isEmpty()) onChange.run();
                return out;
            }
            public int getSlotLimit(int s) { return s<0||s>=2?0:inv.getSlotLimit(s); }
            public boolean isItemValid(int s, ItemStack stack) {
                return s>=0&&s<2&&active.getAsBoolean() && valid.test(stack)
                    && inv.isItemValid(s, stack);
            }
        };
    }
    /** Extract-only view of output slots [2,4) (Item Output Port). */
    public static IItemHandler extractOnly(ItemStackHandler inv,
            Runnable onChange, BooleanSupplier active) {
        return new IItemHandler() {
            public int getSlots() { return 2; }
            public ItemStack getStackInSlot(int s) { return s<0||s>=2?ItemStack.EMPTY:inv.getStackInSlot(2 + s).copy(); }
            public ItemStack insertItem(int s, ItemStack stack, boolean sim) { return stack; }
            public ItemStack extractItem(int s, int amount, boolean sim) {
                if (s<0||s>=2||amount<=0||!active.getAsBoolean()) return ItemStack.EMPTY;
                ItemStack out = inv.extractItem(2 + s, amount, sim);
                if (!sim && !out.isEmpty()) onChange.run();
                return out;
            }
            public int getSlotLimit(int s) { return s<0||s>=2?0:inv.getSlotLimit(2 + s); }
            public boolean isItemValid(int s, ItemStack stack) { return false; }
        };
    }
    /**
     * Controller item capability (audit B6): same directions as the ports,
     * never the raw inventory. Insert valid ingredients into slots 0-1;
     * extract from any slot. Input extraction stays open during
     * processing: the running recipe's inputs were already consumed into
     * its snapshot at start, so whatever remains in slots 0-1 is the
     * player's extra and must be removable (same as GUI / input port).
     */
    public static IItemHandler controllerItems(ItemStackHandler inv,
            Predicate<ItemStack> valid, Runnable onChange, BooleanSupplier active) {
        return new IItemHandler() {
            public int getSlots() { return 4; }
            public ItemStack getStackInSlot(int s) { return s<0||s>=4?ItemStack.EMPTY:inv.getStackInSlot(s).copy(); }
            public ItemStack insertItem(int s, ItemStack stack, boolean sim) {
                if (!active.getAsBoolean() || s < 0 || s >= 2 || !valid.test(stack)) return stack;
                ItemStack left = inv.insertItem(s, stack, sim);
                if (!sim && left.getCount() != stack.getCount()) onChange.run();
                return left;
            }
            public ItemStack extractItem(int s, int amount, boolean sim) {
                if (!active.getAsBoolean() || s < 0 || s>=4 || amount<=0) return ItemStack.EMPTY;
                ItemStack out = inv.extractItem(s, amount, sim);
                if (!sim && !out.isEmpty()) onChange.run();
                return out;
            }
            public int getSlotLimit(int s) { return s<0||s>=4?0:inv.getSlotLimit(s); }
            public boolean isItemValid(int s, ItemStack stack) {
                return active.getAsBoolean() && s >= 0 && s < 2 && valid.test(stack)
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
     * Controller fluid capability (audit B6): fill is routed by fluid
     * type through {@code in}, drain through {@code out} (recipe output,
     * then coolant, then steam). A pipe on the controller can never
     * drain the recipe-input tank or fill the output tank.
     *
     * <p>The two views overlap: {@code in} is [recipe input, coolant,
     * steam] and {@code out} is [recipe output, coolant, steam] over the
     * same four physical tanks. Concatenating them reported six tanks
     * with coolant and steam duplicated (Jade showed each twice), so
     * this view exposes each physical tank exactly once, in the order
     * [recipe input, recipe output, coolant, steam]. Only the recipe
     * output (tank 1) is not fillable; {@code isFluidValid} mirrors the
     * fill routing for the other three.
     */
    public static IFluidHandler controllerFluids(IFluidHandler in, IFluidHandler out,
            Runnable onChange, BooleanSupplier active) {
        return new IFluidHandler() {
            public int getTanks() { return 4; }
            public FluidStack getFluidInTank(int t) {
                return switch (t) {
                    case 0 -> in.getTanks()>0?in.getFluidInTank(0):FluidStack.EMPTY;
                    case 1 -> out.getTanks()>0?out.getFluidInTank(0):FluidStack.EMPTY;
                    case 2 -> in.getTanks()>1?in.getFluidInTank(1):FluidStack.EMPTY;
                    case 3 -> in.getTanks()>2?in.getFluidInTank(2):FluidStack.EMPTY;
                    default -> FluidStack.EMPTY;
                };
            }
            public int getTankCapacity(int t) {
                return switch (t) {
                    case 0 -> in.getTanks()>0?in.getTankCapacity(0):0;
                    case 1 -> out.getTanks()>0?out.getTankCapacity(0):0;
                    case 2 -> in.getTanks()>1?in.getTankCapacity(1):0;
                    case 3 -> in.getTanks()>2?in.getTankCapacity(2):0;
                    default -> 0;
                };
            }
            public boolean isFluidValid(int t, FluidStack s) {
                if (!active.getAsBoolean()) return false;
                return switch (t) {
                    case 0 -> in.getTanks()>0 && in.isFluidValid(0, s);
                    case 2 -> in.getTanks()>1 && in.isFluidValid(1, s);
                    case 3 -> in.getTanks()>2 && in.isFluidValid(2, s);
                    default -> false; // recipe output is drain-only
                };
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
