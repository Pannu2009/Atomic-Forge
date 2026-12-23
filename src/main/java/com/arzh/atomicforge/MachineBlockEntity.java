package com.arzh.atomicforge;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

public class MachineBlockEntity extends BlockEntity {
    public static final int MAX_RING_SIZE = 16;
    public static final int COAL_PER_DIAMOND = 8;
    public static final int STEAM_PER_DIAMOND = 4000;
    public static final int COOLANT_PER_CRAFT = 1000;
    public static final int TANK_BASE_CAP = 10000;
    public static final int TANK_UPGRADE_CAP = 10000;
    public static final int TANK_MAX_UPGRADES = 4;

    public final MachineKind kind;
    public final ItemStackHandler inventory;
    // Water 20C in, cold 4C / ice -15C coolant, scalding 85C out, generic storage.
    public final FluidTank waterTank = new FluidTank(TANK_BASE_CAP,
            stack -> stack.getFluid() == Fluids.WATER);
    public final FluidTank coolantTank = new FluidTank(TANK_BASE_CAP,
            stack -> stack.getFluid() == AtomicForge.COLD_WATER.get()
                    || stack.getFluid() == AtomicForge.ICE_WATER.get());
    public final FluidTank scaldingTank = new FluidTank(TANK_BASE_CAP,
            stack -> stack.getFluid() == AtomicForge.SCALDING_WATER.get());
    public final FluidTank storageTank = new FluidTank(TANK_BASE_CAP);

    public int steam;
    public int fuel;
    public int progress;
    public int maxProgress = 600;
    public int ringSize;
    public int mode;
    // Chiller catalyst charge: how many jobs the loaded coolant can still do.
    public int coolantCharge;
    public int coolantType; // 1 = cold 4C, 2 = ice -15C
    public int jobUnit = 1000;
    public int jobTime = 40;
    public int jobSteamCost;
    private int craftCoolantPaid;
    private int tickCount;

    public final ContainerData data = new ContainerData() {
        @Override public int get(int index) {
            return switch (index) {
                case 0 -> steam;
                case 1 -> progress;
                case 2 -> maxProgress;
                case 3 -> ringSize;
                case 4 -> mode;
                case 5 -> waterTank.getFluidAmount();
                case 6 -> coolantTank.getFluidAmount();
                case 7 -> fluidCode(coolantTank);
                case 8 -> scaldingTank.getFluidAmount();
                case 9 -> storageTank.getFluidAmount();
                case 10 -> storageTank.getCapacity();
                case 11 -> coolantCharge;
                default -> 0;
            };
        }
        @Override public void set(int index, int value) {
            switch (index) {
                case 0 -> steam = value;
                case 1 -> progress = value;
                case 2 -> maxProgress = value;
                case 3 -> ringSize = value;
                case 4 -> mode = value;
                case 11 -> coolantCharge = value;
                default -> { }
            }
        }
        @Override public int getCount() { return 12; }
    };

    public MachineBlockEntity(BlockPos pos, BlockState state) {
        super(AtomicForge.MACHINE_BE.get(), pos, state);
        this.kind = state.getBlock() instanceof MachineBlock machine ? machine.kind : MachineKind.BOILER;
        this.inventory = new ItemStackHandler(kind.slots) {
            @Override public boolean isItemValid(int slot, ItemStack stack) {
                return validSlot(kind, slot, stack);
            }
            @Override protected void onContentsChanged(int slot) {
                setChanged();
            }
        };
    }

    public IItemHandler itemHandler() {
        return inventory;
    }

    // Combined handler so Pipez / other fluid pipes can fill and drain
    // every tank a machine has (e.g. chiller water in + coolant out).
    public IFluidHandler fluidHandler() {
        FluidTank[] tanks = switch (kind) {
            case BOILER -> new FluidTank[]{waterTank};
            case CHILLER -> new FluidTank[]{waterTank, coolantTank};
            case CONTROLLER -> new FluidTank[]{coolantTank, scaldingTank};
            case COOLING_TANK -> new FluidTank[]{storageTank};
            case FLUID_OUTPUT_PORT -> new FluidTank[]{scaldingTank};
            default -> new FluidTank[0];
        };
        if (tanks.length == 0) return null;
        return new IFluidHandler() {
            @Override public int getTanks() { return tanks.length; }
            @Override public FluidStack getFluidInTank(int tank) { return tanks[tank].getFluid(); }
            @Override public int getTankCapacity(int tank) { return tanks[tank].getCapacity(); }
            @Override public boolean isFluidValid(int tank, FluidStack stack) {
                return tanks[tank].isFluidValid(stack);
            }
            @Override public int fill(FluidStack resource, FluidAction action) {
                int best = 0; FluidTank bestTank = null;
                for (FluidTank tank : tanks) {
                    int accepted = tank.fill(resource, FluidAction.SIMULATE);
                    if (accepted > best) { best = accepted; bestTank = tank; }
                }
                if (bestTank == null || best == 0) return 0;
                return action.execute() ? bestTank.fill(resource, action) : best;
            }
            @Override public FluidStack drain(FluidStack resource, FluidAction action) {
                for (FluidTank tank : tanks) {
                    if (!tank.isEmpty() && tank.getFluid().getFluid() == resource.getFluid()) {
                        return tank.drain(resource, action);
                    }
                }
                return FluidStack.EMPTY;
            }
            @Override public FluidStack drain(int maxDrain, FluidAction action) {
                for (FluidTank tank : tanks) {
                    if (!tank.isEmpty()) return tank.drain(maxDrain, action);
                }
                return FluidStack.EMPTY;
            }
        };
    }

    public static int fluidCode(FluidTank tank) {
        if (tank.isEmpty()) return 0;
        Fluid fluid = tank.getFluid().getFluid();
        if (fluid == AtomicForge.COLD_WATER.get()) return 1;
        if (fluid == AtomicForge.ICE_WATER.get()) return 2;
        if (fluid == AtomicForge.SCALDING_WATER.get()) return 3;
        if (fluid == Fluids.WATER) return 4;
        return 0;
    }

    public static boolean validSlot(MachineKind kind, int slot, ItemStack stack) {
        return switch (kind) {
            case BOILER -> slot == 0
                    ? stack.is(Items.COAL) || stack.is(Items.CHARCOAL)
                    : stack.is(Items.WATER_BUCKET);
            case CONTROLLER -> switch (slot) {
                case 0 -> stack.is(Items.COAL);
                case 1 -> stack.is(AtomicForge.COLD_WATER_BUCKET.get())
                        || stack.is(AtomicForge.ICE_WATER_BUCKET.get());
                default -> false;
            };
            case CHILLER -> switch (slot) {
                case 0 -> stack.is(Items.SNOWBALL) || stack.is(Items.ICE)
                        || stack.is(Items.PACKED_ICE) || stack.is(Items.BLUE_ICE)
                        || stack.is(AtomicForge.CRUSHED_ICE.get());
                case 1 -> stack.is(Items.WATER_BUCKET);
                case 2 -> stack.is(Items.BUCKET);
                default -> false;
            };
            case CRUSHER -> slot == 0 && (stack.is(Items.ICE)
                    || stack.is(Items.PACKED_ICE) || stack.is(Items.BLUE_ICE));
            case COOLING_TANK -> switch (slot) {
                case 0 -> isFluidBucket(stack) || stack.is(Items.BUCKET);
                case 2 -> stack.is(AtomicForge.TANK_UPGRADE.get());
                default -> false;
            };
            case FLUID_OUTPUT_PORT -> slot == 0 && stack.is(Items.BUCKET);
            case WASTE_BIN -> stack.is(AtomicForge.RADIOACTIVE_WASTE.get());
            case INPUT_PORT, OUTPUT_PORT -> true;
            case PIPE -> false;
        };
    }

    public static boolean isFluidBucket(ItemStack stack) {
        return stack.is(Items.WATER_BUCKET)
                || stack.is(AtomicForge.COLD_WATER_BUCKET.get())
                || stack.is(AtomicForge.ICE_WATER_BUCKET.get())
                || stack.is(AtomicForge.SCALDING_WATER_BUCKET.get());
    }

    private static FluidStack bucketFluid(ItemStack stack) {
        if (stack.is(Items.WATER_BUCKET)) return new FluidStack(Fluids.WATER, 1000);
        if (stack.is(AtomicForge.COLD_WATER_BUCKET.get()))
            return new FluidStack(AtomicForge.COLD_WATER.get(), 1000);
        if (stack.is(AtomicForge.ICE_WATER_BUCKET.get()))
            return new FluidStack(AtomicForge.ICE_WATER.get(), 1000);
        if (stack.is(AtomicForge.SCALDING_WATER_BUCKET.get()))
            return new FluidStack(AtomicForge.SCALDING_WATER.get(), 1000);
        return FluidStack.EMPTY;
    }

    private static Item bucketFor(Fluid fluid) {
        if (fluid == Fluids.WATER) return Items.WATER_BUCKET;
        if (fluid == AtomicForge.COLD_WATER.get()) return AtomicForge.COLD_WATER_BUCKET.get();
        if (fluid == AtomicForge.ICE_WATER.get()) return AtomicForge.ICE_WATER_BUCKET.get();
        if (fluid == AtomicForge.SCALDING_WATER.get()) return AtomicForge.SCALDING_WATER_BUCKET.get();
        return Items.BUCKET;
    }

    // Bucket in slot -> tank, empty bucket left in the slot.
    private void fillTankFromBucket(int slot, FluidTank tank) {
        ItemStack stack = inventory.getStackInSlot(slot);
        FluidStack fluid = bucketFluid(stack);
        if (fluid.isEmpty()) return;
        if (tank.fill(fluid, IFluidHandler.FluidAction.SIMULATE) == 1000) {
            tank.fill(fluid, IFluidHandler.FluidAction.EXECUTE);
            inventory.setStackInSlot(slot, new ItemStack(Items.BUCKET));
            setChanged();
        }
    }

    // Empty bucket in emptySlot + tank fluid -> filled bucket in outSlot.
    private void drainTankToBucket(int emptySlot, int outSlot, FluidTank tank) {
        if (!inventory.getStackInSlot(emptySlot).is(Items.BUCKET)) return;
        if (!inventory.getStackInSlot(outSlot).isEmpty()) return;
        if (tank.getFluidAmount() < 1000) return;
        Fluid fluid = tank.getFluid().getFluid();
        tank.drain(1000, IFluidHandler.FluidAction.EXECUTE);
        inventory.getStackInSlot(emptySlot).shrink(1);
        inventory.setStackInSlot(outSlot, new ItemStack(bucketFor(fluid)));
        setChanged();
    }

    private void transfer(FluidTank from, FluidTank to, int amount) {
        if (from.isEmpty() || amount <= 0) return;
        FluidStack offer = new FluidStack(from.getFluid().getFluid(),
                Math.min(amount, from.getFluidAmount()));
        int accepted = to.fill(offer, IFluidHandler.FluidAction.SIMULATE);
        if (accepted <= 0) return;
        to.fill(new FluidStack(offer.getFluid(), accepted), IFluidHandler.FluidAction.EXECUTE);
        from.drain(accepted, IFluidHandler.FluidAction.EXECUTE);
        setChanged();
    }

    public int cycleMode() {
        int modes = kind == MachineKind.PIPE ? 3 : 7;
        mode = (mode + 1) % modes;
        setChanged();
        return mode;
    }

    public String modeName() {
        if (kind == MachineKind.PIPE) {
            return switch (mode) {
                case 1 -> "input only";
                case 2 -> "output only";
                default -> "auto";
            };
        }
        if (mode == 0) return "all sides";
        return Direction.values()[mode - 1].getName() + " only";
    }

    public void tickServer() {
        if (level == null) return;
        tickCount++;
        switch (kind) {
            case BOILER -> tickBoiler();
            case PIPE -> tickPipe();
            case CONTROLLER -> tickController();
            case CHILLER -> tickChiller();
            case CRUSHER -> tickCrusher();
            case COOLING_TANK -> tickCoolingTank();
            case FLUID_OUTPUT_PORT -> drainTankToBucket(0, 1, scaldingTank);
            case INPUT_PORT -> { if (tickCount % 10 == 0) tickInputPort(); }
            case OUTPUT_PORT -> { if (tickCount % 10 == 0) tickOutputPort(); }
            case WASTE_BIN -> { }
        }
    }

    private MachineBlockEntity neighbor(Direction dir) {
        if (level == null) return null;
        BlockEntity be = level.getBlockEntity(worldPosition.relative(dir));
        return be instanceof MachineBlockEntity machine ? machine : null;
    }

    private boolean sideAllowed(Direction dir) {
        return mode == 0 || mode - 1 == dir.ordinal();
    }

    private void pushSteam(int amount, boolean toMachinesOnly) {
        for (Direction dir : Direction.values()) {
            if (steam <= 0) return;
            if (kind == MachineKind.BOILER && !sideAllowed(dir)) continue;
            MachineBlockEntity other = neighbor(dir);
            if (other == null || other.kind.steamCap == 0 || other.kind == MachineKind.BOILER) continue;
            if (toMachinesOnly && other.kind != MachineKind.CONTROLLER
                    && other.kind != MachineKind.CHILLER
                    && !(other.kind == MachineKind.PIPE && other.steam < steam - 50)) continue;
            if (other.kind == MachineKind.PIPE && other.mode == 2) continue;
            int move = Math.min(amount, Math.min(steam, other.kind.steamCap - other.steam));
            if (move > 0) {
                steam -= move;
                other.steam += move;
                other.setChanged();
                setChanged();
            }
        }
    }

    private void tickBoiler() {
        fillTankFromBucket(1, waterTank);
        if (fuel <= 0 && !waterTank.isEmpty()) {
            ItemStack coal = inventory.getStackInSlot(0);
            if (!coal.isEmpty()) {
                coal.shrink(1);
                fuel = 1600;
                setChanged();
            }
        }
        if (fuel > 0 && !waterTank.isEmpty() && steam < kind.steamCap) {
            fuel--;
            if (tickCount % 10 == 0) waterTank.drain(1, IFluidHandler.FluidAction.EXECUTE);
            steam = Math.min(kind.steamCap, steam + 10);
            if (tickCount % 20 == 0) setChanged();
        }
        pushSteam(100, false);
    }

    private void tickPipe() {
        if (mode == 1) return;
        pushSteam(80, true);
    }

    public int checkRing() {
        if (level == null) return 0;
        int best = 0;
        for (int size = 7; size <= MAX_RING_SIZE; size++) {
            // Odd: controller centre. Even: controller one off centre,
            // matching the Patchouli blueprint exactly.
            int min = size % 2 == 1 ? -(size / 2) : -(size / 2 - 1);
            int max = min + size - 1;
            boolean complete = true;
            for (int x = min; x <= max && complete; x++) {
                for (int z = min; z <= max; z++) {
                    if (x != min && x != max && z != min && z != max) continue;
                    if (!level.getBlockState(worldPosition.offset(x, 0, z))
                            .is(AtomicForge.ACCELERATOR_COIL.get())) {
                        complete = false;
                        break;
                    }
                }
            }
            if (complete) best = size;
        }
        ringSize = best;
        return best;
    }

    private boolean coolantOkForRing() {
        int code = fluidCode(coolantTank);
        if (ringSize >= 11) return code == 2; // 11x11+ needs ice water -15C
        return code == 1 || code == 2;        // 7x7-9x9 cold 4C is enough
    }

    private boolean canProcess() {
        return ringSize >= 7
                && coolantOkForRing()
                && coolantTank.getFluidAmount() >= (progress == 0 ? COOLANT_PER_CRAFT : 1)
                && scaldingTank.getCapacity() - scaldingTank.getFluidAmount() >= COOLANT_PER_CRAFT
                && inventory.getStackInSlot(0).getCount() >= COAL_PER_DIAMOND
                && (inventory.getStackInSlot(2).isEmpty()
                    || (inventory.getStackInSlot(2).is(Items.DIAMOND)
                        && inventory.getStackInSlot(2).getCount() < 64))
                && (inventory.getStackInSlot(3).isEmpty()
                    || (inventory.getStackInSlot(3).is(AtomicForge.RADIOACTIVE_WASTE.get())
                        && inventory.getStackInSlot(3).getCount() < 64));
    }

    private void tickController() {
        if (tickCount % 20 == 0) checkRing();
        fillTankFromBucket(1, coolantTank);
        // Pull coolant from an adjacent cooling tank, eject scalding water out.
        for (Direction dir : Direction.values()) {
            MachineBlockEntity other = neighbor(dir);
            if (other == null) continue;
            if (other.kind == MachineKind.COOLING_TANK) {
                int code = fluidCode(other.storageTank);
                if (code == 1 || code == 2) transfer(other.storageTank, coolantTank, 100);
                transfer(scaldingTank, other.storageTank, 100);
            } else if (other.kind == MachineKind.FLUID_OUTPUT_PORT) {
                transfer(scaldingTank, other.scaldingTank, 100);
            }
        }
        maxProgress = ringSize >= 15 ? 200 : ringSize >= 11 ? 350 : 600;
        if (!canProcess()) {
            if (progress != 0) { progress = 0; craftCoolantPaid = 0; setChanged(); }
            return;
        }
        int drain = Math.max(1, STEAM_PER_DIAMOND / maxProgress);
        if (steam < drain) return;
        steam -= drain;
        progress++;
        int shouldPay = progress * COOLANT_PER_CRAFT / maxProgress;
        if (shouldPay > craftCoolantPaid) {
            coolantTank.drain(shouldPay - craftCoolantPaid, IFluidHandler.FluidAction.EXECUTE);
            craftCoolantPaid = shouldPay;
        }
        if (progress >= maxProgress) {
            progress = 0;
            craftCoolantPaid = 0;
            inventory.getStackInSlot(0).shrink(COAL_PER_DIAMOND);
            scaldingTank.fill(new FluidStack(AtomicForge.SCALDING_WATER.get(), COOLANT_PER_CRAFT),
                    IFluidHandler.FluidAction.EXECUTE);
            addToSlot(2, new ItemStack(Items.DIAMOND));
            addToSlot(3, new ItemStack(AtomicForge.RADIOACTIVE_WASTE.get()));
        }
        if (tickCount % 20 == 0) setChanged();
    }

    private void addToSlot(int slot, ItemStack stack) {
        ItemStack existing = inventory.getStackInSlot(slot);
        if (existing.isEmpty()) inventory.setStackInSlot(slot, stack);
        else existing.grow(stack.getCount());
    }

    private void loadCoolantCharge() {
        if (coolantCharge > 0) return;
        ItemStack stack = inventory.getStackInSlot(0);
        if (stack.isEmpty()) return;
        // snowball: 1000mb in 4s, small steam cost. ice: 5 buckets, 2s each.
        // packed ice: 10 buckets. blue ice: 5 buckets of ice water.
        // crushed ice: 250mb in 1.2s (1 ice = 24 crushed = 6000mb total).
        if (stack.is(Items.SNOWBALL))      { coolantCharge = 1;  coolantType = 1; jobUnit = 1000; jobTime = 80; jobSteamCost = 50; }
        else if (stack.is(Items.ICE))      { coolantCharge = 5;  coolantType = 1; jobUnit = 1000; jobTime = 40; jobSteamCost = 0; }
        else if (stack.is(Items.PACKED_ICE)) { coolantCharge = 10; coolantType = 1; jobUnit = 1000; jobTime = 40; jobSteamCost = 0; }
        else if (stack.is(Items.BLUE_ICE)) { coolantCharge = 5;  coolantType = 2; jobUnit = 1000; jobTime = 40; jobSteamCost = 0; }
        else if (stack.is(AtomicForge.CRUSHED_ICE.get())) { coolantCharge = 1; coolantType = 1; jobUnit = 250; jobTime = 24; jobSteamCost = 0; }
        else return;
        stack.shrink(1);
        setChanged();
    }

    private void tickChiller() {
        fillTankFromBucket(1, waterTank);
        drainTankToBucket(2, 3, coolantTank);
        // Push finished coolant to an adjacent cooling tank or controller.
        for (Direction dir : Direction.values()) {
            MachineBlockEntity other = neighbor(dir);
            if (other == null) continue;
            if (other.kind == MachineKind.COOLING_TANK) transfer(coolantTank, other.storageTank, 100);
            else if (other.kind == MachineKind.CONTROLLER) transfer(coolantTank, other.coolantTank, 100);
        }
        loadCoolantCharge();
        maxProgress = jobTime;
        Fluid outFluid = coolantType == 2 ? AtomicForge.ICE_WATER.get() : AtomicForge.COLD_WATER.get();
        boolean outputOk = coolantTank.isEmpty()
                || coolantTank.getFluid().getFluid() == outFluid;
        boolean ready = coolantCharge > 0
                && waterTank.getFluidAmount() >= jobUnit
                && outputOk
                && coolantTank.getCapacity() - coolantTank.getFluidAmount() >= jobUnit
                && steam >= jobSteamCost;
        if (!ready) {
            if (progress != 0) { progress = 0; setChanged(); }
            return;
        }
        if (progress == 0) {
            steam -= jobSteamCost;
            waterTank.drain(jobUnit, IFluidHandler.FluidAction.EXECUTE);
        }
        progress++;
        if (progress >= jobTime) {
            progress = 0;
            coolantCharge--;
            coolantTank.fill(new FluidStack(outFluid, jobUnit), IFluidHandler.FluidAction.EXECUTE);
        }
        if (tickCount % 20 == 0) setChanged();
    }

    private int crushedYield(ItemStack stack) {
        if (stack.is(Items.ICE)) return 24;
        if (stack.is(Items.PACKED_ICE)) return 48;
        if (stack.is(Items.BLUE_ICE)) return 96;
        return 0;
    }

    private void tickCrusher() {
        maxProgress = 40; // 2 seconds
        ItemStack input = inventory.getStackInSlot(0);
        int yield = crushedYield(input);
        int space = 0;
        for (int slot = 1; slot <= 2; slot++) {
            ItemStack out = inventory.getStackInSlot(slot);
            if (out.isEmpty()) space += 64;
            else if (out.is(AtomicForge.CRUSHED_ICE.get())) space += 64 - out.getCount();
        }
        if (yield == 0 || space < yield) {
            if (progress != 0) { progress = 0; setChanged(); }
            return;
        }
        progress++;
        if (progress >= maxProgress) {
            progress = 0;
            input.shrink(1);
            int left = yield;
            for (int slot = 1; slot <= 2 && left > 0; slot++) {
                ItemStack out = inventory.getStackInSlot(slot);
                int put = Math.min(left, out.isEmpty() ? 64 : 64 - out.getCount());
                if (put <= 0) continue;
                if (out.isEmpty()) inventory.setStackInSlot(slot,
                        new ItemStack(AtomicForge.CRUSHED_ICE.get(), put));
                else out.grow(put);
                left -= put;
            }
        }
        if (tickCount % 20 == 0) setChanged();
    }

    private void tickCoolingTank() {
        int upgrades = Math.min(TANK_MAX_UPGRADES, inventory.getStackInSlot(2).getCount());
        storageTank.setCapacity(TANK_BASE_CAP + upgrades * TANK_UPGRADE_CAP);
        if (isFluidBucket(inventory.getStackInSlot(0))) fillTankFromBucket(0, storageTank);
        else drainTankToBucket(0, 1, storageTank);
    }

    private void tickInputPort() {
        ItemStack stack = inventory.getStackInSlot(0);
        if (stack.isEmpty()) return;
        for (Direction dir : Direction.values()) {
            if (!sideAllowed(dir)) continue;
            MachineBlockEntity other = neighbor(dir);
            if (other == null || other.kind == MachineKind.INPUT_PORT
                    || other.kind == MachineKind.OUTPUT_PORT || other.kind == MachineKind.PIPE) continue;
            ItemStack remainder = ItemHandlerHelper.insertItem(other.inventory, stack.copy(), false);
            inventory.setStackInSlot(0, remainder);
            if (remainder.isEmpty()) return;
            stack = remainder;
        }
    }

    private void tickOutputPort() {
        if (!inventory.getStackInSlot(0).isEmpty()) return;
        for (Direction dir : Direction.values()) {
            if (!sideAllowed(dir)) continue;
            MachineBlockEntity other = neighbor(dir);
            if (other == null) continue;
            int[] slots = switch (other.kind) {
                case CONTROLLER -> new int[]{2, 3};
                case CHILLER -> new int[]{3};
                case CRUSHER -> new int[]{1, 2};
                case COOLING_TANK, FLUID_OUTPUT_PORT -> new int[]{1};
                case WASTE_BIN -> new int[]{0, 1, 2, 3, 4, 5, 6, 7, 8};
                default -> new int[0];
            };
            for (int slot : slots) {
                ItemStack pulled = other.inventory.extractItem(slot, 64, false);
                if (!pulled.isEmpty()) {
                    inventory.setStackInSlot(0, pulled);
                    return;
                }
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.put("inv", inventory.serializeNBT(provider));
        tag.put("waterTank", waterTank.writeToNBT(provider, new CompoundTag()));
        tag.put("coolantTank", coolantTank.writeToNBT(provider, new CompoundTag()));
        tag.put("scaldingTank", scaldingTank.writeToNBT(provider, new CompoundTag()));
        tag.put("storageTank", storageTank.writeToNBT(provider, new CompoundTag()));
        tag.putInt("steam", steam);
        tag.putInt("fuel", fuel);
        tag.putInt("progress", progress);
        tag.putInt("ring", ringSize);
        tag.putInt("mode", mode);
        tag.putInt("charge", coolantCharge);
        tag.putInt("chargeType", coolantType);
        tag.putInt("jobUnit", jobUnit);
        tag.putInt("jobTime", jobTime);
        tag.putInt("jobSteam", jobSteamCost);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        if (tag.contains("inv")) inventory.deserializeNBT(provider, tag.getCompound("inv"));
        if (tag.contains("waterTank")) waterTank.readFromNBT(provider, tag.getCompound("waterTank"));
        if (tag.contains("coolantTank")) coolantTank.readFromNBT(provider, tag.getCompound("coolantTank"));
        if (tag.contains("scaldingTank")) scaldingTank.readFromNBT(provider, tag.getCompound("scaldingTank"));
        if (tag.contains("storageTank")) storageTank.readFromNBT(provider, tag.getCompound("storageTank"));
        steam = tag.getInt("steam");
        fuel = tag.getInt("fuel");
        progress = tag.getInt("progress");
        ringSize = tag.getInt("ring");
        mode = tag.getInt("mode");
        coolantCharge = tag.getInt("charge");
        coolantType = tag.getInt("chargeType");
        if (tag.contains("jobUnit")) jobUnit = tag.getInt("jobUnit");
        if (tag.contains("jobTime")) jobTime = tag.getInt("jobTime");
        jobSteamCost = tag.getInt("jobSteam");
    }
}
