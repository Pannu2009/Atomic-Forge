package com.arzh.atomicforge;

import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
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
import java.util.ArrayList;
import java.util.List;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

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
    // Every tank marks its owner dirty on any fill/drain, including
    // capability (Pipez/Mekanism) transfers - otherwise fluid changes
    // were never saved or synced.
    private FluidTank tank(java.util.function.Predicate<FluidStack> valid) {
        return new FluidTank(TANK_BASE_CAP, valid) {
            @Override protected void onContentsChanged() { setChanged(); }
        };
    }
    // Water 20C in, cold 4C / ice -15C coolant, scalding 85C out, generic storage.
    public final FluidTank waterTank = tank(stack -> stack.getFluid() == Fluids.WATER);
    public final FluidTank coolantTank = tank(stack -> stack.getFluid() == AtomicForge.COLD_WATER.get()
                    || stack.getFluid() == AtomicForge.ICE_WATER.get());
    public final FluidTank scaldingTank = tank(stack -> stack.getFluid() == AtomicForge.SCALDING_WATER.get());
    public final FluidTank storageTank = tank(stack -> true);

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
    // Wrench form/unform latch and the ring this controller owns.
    public boolean ringManualOff;
    // FE power: heat generator makes it, cable moves it, pump uses it.
    public int energy;
    public int burnTicks;
    public boolean dismantling;
    public BlockPos corePos;
    public final List<BlockPos> ringPorts = new ArrayList<>();

    // Client-side cache for menu data: ContainerData.set() is how the
    // server syncs values to the GUI. Every index must be stored, or
    // gauges freeze at zero in multiplayer.
    private final int[] syncCache = new int[16];
    private boolean isClient() {
        return level != null && level.isClientSide;
    }

    public final ContainerData data = new ContainerData() {
        @Override public int get(int index) {
            if (isClient()) return syncCache[index];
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
                case 12 -> energy;
                case 13 -> energyCap();
                case 14 -> fluidCode(storageTank);
                case 15 -> ringPorts.size();
                default -> 0;
            };
        }
        @Override public void set(int index, int value) {
            if (index >= 0 && index < syncCache.length) syncCache[index] = value;
            switch (index) {
                case 0 -> steam = value;
                case 1 -> progress = value;
                case 2 -> maxProgress = value;
                case 3 -> ringSize = value;
                case 4 -> mode = value;
                case 11 -> coolantCharge = value;
                case 12 -> energy = value;
                default -> { }
            }
        }
        @Override public int getCount() { return 16; }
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

    // ---- Shared capability handlers (items / fluids / FE) ----
    // One cached handler per machine, with per-slot and per-tank roles:
    // pipes can only insert into input slots, only extract from output
    // slots (or empty buckets), only fill input tanks and only drain
    // output tanks. That stops Pipez pulling coal out of a boiler,
    // draining a chiller's water instead of its coolant, or filling a
    // heat generator with FE.

    private IItemHandler cachedItemHandler;
    private IFluidHandler cachedFluidHandler;
    private boolean fluidHandlerBuilt;
    private IEnergyStorage cachedEnergyHandler;

    public boolean capabilitySideAllowed(Direction side) {
        if (side == null || kind == MachineKind.PIPE) return true;
        return mode == 0 || mode - 1 == side.ordinal();
    }

    private boolean insertableSlot(int slot, ItemStack stack) {
        if (kind == MachineKind.OUTPUT_PORT) return false;
        if (kind == MachineKind.INPUT_PORT) return true;
        return validSlot(kind, slot, stack) && !outputSlot(slot);
    }

    private boolean outputSlot(int slot) {
        return switch (kind) {
            case CONTROLLER -> slot >= 2;
            case CHILLER -> slot == 3;
            case CRUSHER -> slot >= 1;
            case COOLING_TANK -> slot == 1;
            case FLUID_OUTPUT_PORT, WATER_PUMP -> slot == 1;
            default -> false;
        };
    }

    private boolean extractableSlot(int slot, ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (kind == MachineKind.INPUT_PORT) return false;
        if (kind == MachineKind.OUTPUT_PORT || kind == MachineKind.WASTE_BIN) return true;
        if (outputSlot(slot)) return true;
        // Empty buckets left behind by bucket-fed inputs can be pulled out.
        if (stack.is(Items.BUCKET)) {
            return switch (kind) {
                case BOILER -> slot == 1;
                case CONTROLLER, CHILLER -> slot == 1;
                case HEAT_GENERATOR -> slot == 0;
                default -> false;
            };
        }
        return kind == MachineKind.COOLING_TANK && slot == 2;
    }

    public IItemHandler itemHandler() {
        if (kind.slots == 0) return null;
        if (cachedItemHandler != null) return cachedItemHandler;
        cachedItemHandler = new IItemHandler() {
            @Override public int getSlots() { return inventory.getSlots(); }
            @Override public ItemStack getStackInSlot(int slot) {
                return inventory.getStackInSlot(slot);
            }
            @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                if (!insertableSlot(slot, stack)) return stack;
                return inventory.insertItem(slot, stack, simulate);
            }
            @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
                if (!extractableSlot(slot, inventory.getStackInSlot(slot))) return ItemStack.EMPTY;
                return inventory.extractItem(slot, amount, simulate);
            }
            @Override public int getSlotLimit(int slot) { return inventory.getSlotLimit(slot); }
            @Override public boolean isItemValid(int slot, ItemStack stack) {
                return insertableSlot(slot, stack);
            }
        };
        return cachedItemHandler;
    }

    // tank == null means the virtual steam tank backed by the steam int,
    // so fluid pipes (Pipez/Mekanism) can move real steam fluid.
    private record TankRole(FluidTank tank, boolean canFill, boolean canDrain) { }

    private List<TankRole> tankRoles() {
        // Listed in drain-priority order: drain(max) must return the
        // machine's output fluid, never its input.
        return switch (kind) {
            case BOILER -> List.of(
                    new TankRole(null, false, true),
                    new TankRole(waterTank, true, false));
            case PIPE -> List.of(new TankRole(null, true, true));
            case CONTROLLER -> List.of(
                    new TankRole(scaldingTank, false, true),
                    new TankRole(coolantTank, true, false),
                    new TankRole(null, true, false));
            case CHILLER -> List.of(
                    new TankRole(coolantTank, false, true),
                    new TankRole(waterTank, true, false),
                    new TankRole(null, true, false));
            case COOLING_TANK -> List.of(new TankRole(storageTank, true, true));
            case FLUID_OUTPUT_PORT -> List.of(new TankRole(scaldingTank, true, true));
            case WATER_PUMP -> List.of(new TankRole(waterTank, false, true));
            case INPUT_PORT -> List.of(new TankRole(coolantTank, true, true));
            case OUTPUT_PORT -> List.of(new TankRole(scaldingTank, false, true));
            default -> List.of();
        };
    }

    private boolean steamFillAllowed() {
        return kind != MachineKind.PIPE || mode != 2; // output-only pipe: no fill
    }

    private boolean steamDrainAllowed() {
        return kind != MachineKind.PIPE || mode != 1; // input-only pipe: no drain
    }

    public IFluidHandler fluidHandler() {
        if (fluidHandlerBuilt) return cachedFluidHandler;
        fluidHandlerBuilt = true;
        List<TankRole> roles = tankRoles();
        if (roles.isEmpty()) return null;
        cachedFluidHandler = new IFluidHandler() {
            @Override public int getTanks() { return roles.size(); }
            @Override public FluidStack getFluidInTank(int tank) {
                TankRole role = roles.get(tank);
                if (role.tank() == null) {
                    return steam > 0 ? new FluidStack(AtomicForge.STEAM.get(), steam)
                            : FluidStack.EMPTY;
                }
                return role.tank().getFluid().copy();
            }
            @Override public int getTankCapacity(int tank) {
                TankRole role = roles.get(tank);
                return role.tank() == null ? kind.steamCap : role.tank().getCapacity();
            }
            @Override public boolean isFluidValid(int tank, FluidStack stack) {
                TankRole role = roles.get(tank);
                if (!role.canFill()) return false;
                if (role.tank() == null) {
                    return stack.getFluid() == AtomicForge.STEAM.get() && steamFillAllowed();
                }
                return role.tank().isFluidValid(stack);
            }
            @Override public int fill(FluidStack resource, FluidAction action) {
                if (resource.isEmpty() || resource.getAmount() <= 0) return 0;
                int best = 0;
                TankRole bestRole = null;
                for (TankRole role : roles) {
                    if (!role.canFill()) continue;
                    int accepted;
                    if (role.tank() == null) {
                        if (resource.getFluid() != AtomicForge.STEAM.get()
                                || !steamFillAllowed()) continue;
                        accepted = Math.min(resource.getAmount(), kind.steamCap - steam);
                    } else {
                        accepted = role.tank().fill(resource, FluidAction.SIMULATE);
                    }
                    if (accepted > best) { best = accepted; bestRole = role; }
                }
                if (bestRole == null || best <= 0) return 0;
                if (action.execute()) {
                    if (bestRole.tank() == null) {
                        steam += best;
                        setChanged();
                    } else {
                        best = bestRole.tank().fill(
                                new FluidStack(resource.getFluid(), best), action);
                    }
                }
                return best;
            }
            @Override public FluidStack drain(FluidStack resource, FluidAction action) {
                if (resource.isEmpty() || resource.getAmount() <= 0) return FluidStack.EMPTY;
                for (TankRole role : roles) {
                    if (!role.canDrain()) continue;
                    if (role.tank() == null) {
                        if (resource.getFluid() != AtomicForge.STEAM.get()
                                || !steamDrainAllowed() || steam <= 0) continue;
                        int taken = Math.min(resource.getAmount(), steam);
                        if (action.execute()) { steam -= taken; setChanged(); }
                        return new FluidStack(AtomicForge.STEAM.get(), taken);
                    }
                    if (!role.tank().isEmpty()
                            && role.tank().getFluid().getFluid() == resource.getFluid()) {
                        return role.tank().drain(resource, action);
                    }
                }
                return FluidStack.EMPTY;
            }
            @Override public FluidStack drain(int maxDrain, FluidAction action) {
                if (maxDrain <= 0) return FluidStack.EMPTY;
                for (TankRole role : roles) {
                    if (!role.canDrain()) continue;
                    if (role.tank() == null) {
                        if (!steamDrainAllowed() || steam <= 0) continue;
                        int taken = Math.min(maxDrain, steam);
                        if (action.execute()) { steam -= taken; setChanged(); }
                        return new FluidStack(AtomicForge.STEAM.get(), taken);
                    }
                    if (!role.tank().isEmpty()) return role.tank().drain(maxDrain, action);
                }
                return FluidStack.EMPTY;
            }
        };
        return cachedFluidHandler;
    }

    public int energyCap() {
        return switch (kind) {
            case HEAT_GENERATOR -> 100000;
            case WATER_PUMP -> 10000;
            case FE_CABLE -> 5000;
            default -> 0;
        };
    }

    public IEnergyStorage energyHandler() {
        if (energyCap() == 0) return null;
        if (cachedEnergyHandler != null) return cachedEnergyHandler;
        cachedEnergyHandler = new IEnergyStorage() {
            @Override public int receiveEnergy(int amount, boolean simulate) {
                if (amount <= 0 || !canReceive()) return 0;
                int accepted = Math.min(amount, energyCap() - energy);
                if (!simulate && accepted > 0) { energy += accepted; setChanged(); }
                return Math.max(0, accepted);
            }
            @Override public int extractEnergy(int amount, boolean simulate) {
                if (amount <= 0 || !canExtract()) return 0;
                int taken = Math.min(amount, energy);
                if (!simulate && taken > 0) { energy -= taken; setChanged(); }
                return taken;
            }
            @Override public int getEnergyStored() { return energy; }
            @Override public int getMaxEnergyStored() { return energyCap(); }
            // Generator only gives, pump only takes, cable does both.
            @Override public boolean canExtract() { return kind != MachineKind.WATER_PUMP; }
            @Override public boolean canReceive() { return kind != MachineKind.HEAT_GENERATOR; }
        };
        return cachedEnergyHandler;
    }

    private void pushEnergy(int budget) {
        if (level == null) return;
        int left = budget;
        for (Direction dir : Direction.values()) {
            if (energy <= 0 || left <= 0) return;
            if (!sideAllowed(dir)) continue;
            BlockPos pos = worldPosition.relative(dir);
            if (level.getBlockEntity(pos) instanceof MachineBlockEntity m) {
                if (m.kind == MachineKind.HEAT_GENERATOR) continue;
                // Cables balance instead of draining each other dry.
                if (m.kind == MachineKind.FE_CABLE && m.energy >= energy) continue;
            }
            IEnergyStorage other = level.getCapability(
                    Capabilities.EnergyStorage.BLOCK, pos, dir.getOpposite());
            if (other == null || !other.canReceive()) continue;
            int accepted = other.receiveEnergy(Math.min(left, energy), false);
            if (accepted > 0) {
                energy -= accepted;
                left -= accepted;
                setChanged();
            }
        }
    }

    public static int fluidCode(FluidTank tank) {
        if (tank.isEmpty()) return 0;
        Fluid fluid = tank.getFluid().getFluid();
        if (fluid == AtomicForge.COLD_WATER.get()) return 1;
        if (fluid == AtomicForge.ICE_WATER.get()) return 2;
        if (fluid == AtomicForge.SCALDING_WATER.get()) return 3;
        if (fluid == Fluids.WATER) return 4;
        if (fluid == AtomicForge.STEAM.get()) return 5;
        return 0;
    }

    public static boolean validSlot(MachineKind kind, int slot, ItemStack stack) {
        return switch (kind) {
            case BOILER -> slot == 0
                    ? stack.is(Items.COAL) || stack.is(Items.CHARCOAL)
                    : stack.is(Items.WATER_BUCKET);
            case CONTROLLER -> switch (slot) {
                case 0 -> TransmutationRecipes.isInput(stack.getItem());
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
            case FLUID_OUTPUT_PORT, WATER_PUMP -> slot == 0 && stack.is(Items.BUCKET);
            case WASTE_BIN -> stack.is(AtomicForge.RADIOACTIVE_WASTE.get());
            case HEAT_GENERATOR -> slot == 0 && stack.is(Items.LAVA_BUCKET);
            case INPUT_PORT, OUTPUT_PORT -> true;
            case PIPE, FE_CABLE -> false;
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
            case WATER_PUMP -> tickWaterPump();
            case HEAT_GENERATOR -> tickHeatGenerator();
            case FE_CABLE -> pushEnergy(200);
            case INPUT_PORT -> { if (tickCount % 10 == 0) tickInputPort(); }
            case OUTPUT_PORT -> { if (tickCount % 10 == 0) tickOutputPort(); }
            case WASTE_BIN -> { }
        }
        if (tickCount % 10 == 0 && level instanceof net.minecraft.server.level.ServerLevel) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, 3);
        }
    }

    // Client sync: scalars + tanks (not inventory - menus sync slots).
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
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
        tag.putBoolean("ringManualOff", ringManualOff);
        tag.putInt("energy", energy);
        tag.putInt("burnTicks", burnTicks);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket pkt,
                             HolderLookup.Provider provider) {
        loadAdditional(pkt.getTag(), provider);
    }

    private MachineBlockEntity neighbor(Direction dir) {
        if (level == null) return null;
        BlockEntity be = level.getBlockEntity(worldPosition.relative(dir));
        return be instanceof MachineBlockEntity machine ? machine : null;
    }

    private boolean sideAllowed(Direction dir) {
        return mode == 0 || mode - 1 == dir.ordinal();
    }

    // Steam network: boiler -> pipes -> controller/chiller, plus direct
    // adjacency. Pipe modes: auto = both ways; input only = entry pipe
    // (accepts steam, passes to pipes, does not deliver to machines);
    // output only = exit pipe (fed by pipes, not straight from a
    // boiler, delivers to machines). Pipe-to-pipe flow equalises
    // downhill so a long run cannot oscillate or deadlock.
    private void pushSteam(int budget, boolean toMachinesOnly) {
        int left = budget;
        for (Direction dir : Direction.values()) {
            if (steam <= 0 || left <= 0) return;
            if (kind == MachineKind.BOILER && !sideAllowed(dir)) continue;
            MachineBlockEntity other = neighbor(dir);
            if (other == null || other.kind.steamCap == 0 || other.kind == MachineKind.BOILER) continue;
            boolean otherIsPipe = other.kind == MachineKind.PIPE;
            if (toMachinesOnly && !otherIsPipe
                    && other.kind != MachineKind.CONTROLLER
                    && other.kind != MachineKind.CHILLER) continue;
            if (otherIsPipe && other.mode == 2 && kind == MachineKind.BOILER) continue;
            if (kind == MachineKind.PIPE && mode == 1 && !otherIsPipe) continue;
            int room = other.kind.steamCap - other.steam;
            if (room <= 0) continue;
            int move = Math.min(left, Math.min(steam, room));
            if (otherIsPipe && kind == MachineKind.PIPE) {
                int diff = steam - other.steam;
                if (diff <= 0) continue;
                move = Math.min(move, (diff + 1) / 2);
            }
            if (move > 0) {
                steam -= move;
                other.steam += move;
                left -= move;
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
        pushSteam(80, true);
    }

    public static int maxPorts(int size) {
        // Ports can sit ANYWHERE on the ring sides (not only the
        // middle) and there can be many: every non-corner perimeter
        // block may be a port. Corners stay coil.
        // 7x7 -> 20 ports, 16x16 -> 56 ports.
        return Math.max(0, 4 * (size - 2));
    }

    private boolean isRingPort(BlockState state) {
        return state.is(AtomicForge.INPUT_PORT.get())
                || state.is(AtomicForge.OUTPUT_PORT.get())
                || state.is(AtomicForge.FLUID_OUTPUT_PORT.get());
    }

    // Ring layout: Accelerator Core in the centre, coil square around it
    // (input/output/fluid ports may replace side coils, corners stay
    // coil), controller outside the ring touching a side block.
    public int checkRing() {
        if (level == null) return 0;
        int best = 0;
        BlockPos bestCore = null;
        int bestMin = 0;
        int bestMax = 0;
        List<BlockPos> bestPorts = new ArrayList<>();
        List<BlockPos> cores = new ArrayList<>();
        for (int dx = -MAX_RING_SIZE - 1; dx <= MAX_RING_SIZE + 1; dx++) {
            for (int dz = -MAX_RING_SIZE - 1; dz <= MAX_RING_SIZE + 1; dz++) {
                BlockPos pos = worldPosition.offset(dx, 0, dz);
                if (level.getBlockState(pos).is(AtomicForge.ACCELERATOR_CORE.get())) {
                    cores.add(pos);
                }
            }
        }
        for (BlockPos core : cores) {
            int cx = worldPosition.getX() - core.getX();
            int cz = worldPosition.getZ() - core.getZ();
            for (int size = 7; size <= MAX_RING_SIZE; size++) {
                // Odd: core dead centre. Even: core one block off centre,
                // matching the Patchouli blueprint exactly.
                int min = size % 2 == 1 ? -(size / 2) : -(size / 2 - 1);
                int max = min + size - 1;
                // Controller must sit outside, beside a ring side block.
                boolean beside = ((cx == min - 1 || cx == max + 1) && cz >= min && cz <= max)
                        || ((cz == min - 1 || cz == max + 1) && cx >= min && cx <= max);
                if (!beside) continue;
                boolean complete = true;
                int ports = 0;
                List<BlockPos> foundPorts = new ArrayList<>();
                for (int x = min; x <= max && complete; x++) {
                    for (int z = min; z <= max; z++) {
                        if (x != min && x != max && z != min && z != max) continue;
                        BlockPos pos = core.offset(x, 0, z);
                        BlockState state = level.getBlockState(pos);
                        boolean corner = (x == min || x == max) && (z == min || z == max);
                        if (state.is(AtomicForge.ACCELERATOR_COIL.get())) continue;
                        if (!corner && isRingPort(state)) {
                            ports++;
                            foundPorts.add(pos);
                            continue;
                        }
                        complete = false;
                        break;
                    }
                }
                if (complete && ports <= maxPorts(size) && size > best) {
                    best = size;
                    bestCore = core;
                    bestMin = min;
                    bestMax = max;
                    bestPorts = foundPorts;
                }
            }
        }
        if (ringManualOff) {
            ringSize = 0;
            corePos = bestCore;
            ringPorts.clear();
            if (bestCore != null) updateFormed(bestCore, 0, 0, 0);
            return 0;
        }
        ringSize = best;
        corePos = bestCore;
        ringPorts.clear();
        ringPorts.addAll(bestPorts);
        if (bestCore != null) {
            updateFormed(bestCore, best, bestMin, bestMax);
        } else {
            // No valid ring: un-form coils/core near this controller.
            clearFormedAround(level, worldPosition);
        }
        return best;
    }

    // Complete ring: coils join into one structure (formed arms along the
    // perimeter, corners turn, ports break the beam where they sit) and
    // the core lights its beam. Incomplete: everything separate again.
    private void updateFormed(BlockPos core, int size, int min, int max) {
        if (level == null || level.isClientSide) return;
        BlockState coreState = level.getBlockState(core);
        if (coreState.is(AtomicForge.ACCELERATOR_CORE.get())) {
            BlockState wantedCore = coreState.setValue(CoreBlock.FORMED, size >= 7);
            if (!wantedCore.equals(coreState)) level.setBlock(core, wantedCore, 3);
        }
        for (int x = -MAX_RING_SIZE; x <= MAX_RING_SIZE; x++) {
            for (int z = -MAX_RING_SIZE; z <= MAX_RING_SIZE; z++) {
                BlockPos pos = core.offset(x, 0, z);
                BlockState state = level.getBlockState(pos);
                if (!state.is(AtomicForge.ACCELERATOR_COIL.get())) continue;
                boolean onRing = size >= 7
                        && x >= min && x <= max && z >= min && z <= max
                        && (x == min || x == max || z == min || z == max);
                // Arms only reach a neighbour that is also a ring coil,
                // so a port space visibly breaks the beam.
                BlockState wanted = state
                        .setValue(CoilBlock.FORMED, onRing)
                        .setValue(CoilBlock.NORTH, onRing && z > min && (x == min || x == max)
                                && isCoil(core.offset(x, 0, z - 1)))
                        .setValue(CoilBlock.SOUTH, onRing && z < max && (x == min || x == max)
                                && isCoil(core.offset(x, 0, z + 1)))
                        .setValue(CoilBlock.WEST, onRing && x > min && (z == min || z == max)
                                && isCoil(core.offset(x - 1, 0, z)))
                        .setValue(CoilBlock.EAST, onRing && x < max && (z == min || z == max)
                                && isCoil(core.offset(x + 1, 0, z)));
                if (!wanted.equals(state)) {
                    level.setBlock(pos, wanted, 3);
                }
            }
        }
    }

    private boolean isCoil(BlockPos pos) {
        return level != null
                && level.getBlockState(pos).is(AtomicForge.ACCELERATOR_COIL.get());
    }

    // Wrench form/unform toggle. Returns the formed ring size, or 0.
    public int toggleRingFormed() {
        ringManualOff = !ringManualOff;
        setChanged();
        return checkRing();
    }

    // Controller removed / ring broken: un-form joined coils and cores.
    public static void clearFormedAround(net.minecraft.world.level.Level level, BlockPos center) {
        if (level.isClientSide) return;
        int r = MAX_RING_SIZE + 2;
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                BlockPos pos = center.offset(x, 0, z);
                BlockState state = level.getBlockState(pos);
                if (state.is(AtomicForge.ACCELERATOR_COIL.get())
                        && state.getValue(CoilBlock.FORMED)) {
                    level.setBlock(pos, state
                            .setValue(CoilBlock.FORMED, false)
                            .setValue(CoilBlock.NORTH, false)
                            .setValue(CoilBlock.EAST, false)
                            .setValue(CoilBlock.SOUTH, false)
                            .setValue(CoilBlock.WEST, false), 3);
                } else if (state.is(AtomicForge.ACCELERATOR_CORE.get())
                        && state.getValue(CoreBlock.FORMED)) {
                    level.setBlock(pos, state.setValue(CoreBlock.FORMED, false), 3);
                }
            }
        }
    }

    private boolean coolantOkForRing() {
        int code = fluidCode(coolantTank);
        if (ringSize >= 11) return code == 2; // 11x11+ needs ice water -15C
        return code == 1 || code == 2;        // 7x7-10x10 cold 4C is enough
    }

    private TransmutationRecipes.Recipe currentRecipe() {
        ItemStack input = inventory.getStackInSlot(0);
        if (input.isEmpty()) return null;
        return TransmutationRecipes.find(input.getItem(), input.getCount(), ringSize);
    }

    private boolean canProcess(TransmutationRecipes.Recipe recipe) {
        if (recipe == null) return false;
        ItemStack out = inventory.getStackInSlot(2);
        return ringSize >= 7
                && coolantOkForRing()
                && coolantTank.getFluidAmount() >= (progress == 0 ? recipe.coolant() : 1)
                && scaldingTank.getCapacity() - scaldingTank.getFluidAmount() >= recipe.coolant()
                && (out.isEmpty() || (out.is(recipe.output())
                        && out.getCount() + recipe.outputCount() <= 64))
                && (inventory.getStackInSlot(3).isEmpty()
                    || (inventory.getStackInSlot(3).is(AtomicForge.RADIOACTIVE_WASTE.get())
                        && inventory.getStackInSlot(3).getCount() < 64));
    }

    // Ring-side ports work with the controller across the ring.
    private void tickRingPorts() {
        if (level == null) return;
        for (BlockPos pos : ringPorts) {
            if (!(level.getBlockEntity(pos) instanceof MachineBlockEntity port)) continue;
            switch (port.kind) {
                case INPUT_PORT -> {
                    ItemStack stack = port.inventory.getStackInSlot(0);
                    if (!stack.isEmpty()) {
                        ItemStack rest = ItemHandlerHelper.insertItem(inventory, stack.copy(), false);
                        port.inventory.setStackInSlot(0, rest);
                        port.setChanged();
                    }
                    transfer(port.coolantTank, coolantTank, 200);
                }
                case OUTPUT_PORT -> {
                    if (port.inventory.getStackInSlot(0).isEmpty()) {
                        for (int slot = 2; slot <= 3; slot++) {
                            ItemStack pulled = inventory.extractItem(slot, 64, false);
                            if (!pulled.isEmpty()) {
                                port.inventory.setStackInSlot(0, pulled);
                                break;
                            }
                        }
                    }
                }
                case FLUID_OUTPUT_PORT -> transfer(scaldingTank, port.scaldingTank, 200);
                default -> { }
            }
            if (port.kind == MachineKind.OUTPUT_PORT) {
                transfer(scaldingTank, port.scaldingTank, 200);
            }
        }
    }

    private void tickController() {
        if (tickCount % 20 == 0) checkRing();
        if (tickCount % 10 == 0 && ringSize >= 7) tickRingPorts();
        fillTankFromBucket(1, coolantTank);
        // Pull coolant from an adjacent cooling tank, eject scalding water out.
        for (Direction dir : Direction.values()) {
            if (!sideAllowed(dir)) continue;
            MachineBlockEntity other = neighbor(dir);
            if (other == null) continue;
            if (other.kind == MachineKind.COOLING_TANK) {
                int code = fluidCode(other.storageTank);
                if (code == 1 || code == 2) transfer(other.storageTank, coolantTank, 100);
                else transfer(scaldingTank, other.storageTank, 100);
            } else if (other.kind == MachineKind.FLUID_OUTPUT_PORT
                    || other.kind == MachineKind.OUTPUT_PORT) {
                transfer(scaldingTank, other.scaldingTank, 100);
            } else if (other.kind == MachineKind.INPUT_PORT) {
                transfer(other.coolantTank, coolantTank, 100);
            }
        }
        TransmutationRecipes.Recipe recipe = currentRecipe();
        if (recipe != null) {
            int speed = ringSize >= 15 ? 200 : ringSize >= 11 ? 350 : 600;
            maxProgress = Math.max(20, recipe.baseTicks() * speed / 600);
        }
        if (recipe == null) {
            if (progress != 0) { progress = 0; craftCoolantPaid = 0; setChanged(); }
            return;
        }
        // Pause, never reset: steam and coolant already paid stay paid.
        if (!canProcess(recipe)) return;
        int drain = Math.max(1, recipe.steam() / maxProgress);
        if (steam < drain) return;
        steam -= drain;
        progress++;
        int shouldPay = progress * recipe.coolant() / maxProgress;
        if (shouldPay > craftCoolantPaid) {
            coolantTank.drain(shouldPay - craftCoolantPaid, IFluidHandler.FluidAction.EXECUTE);
            craftCoolantPaid = shouldPay;
        }
        if (progress >= maxProgress) {
            progress = 0;
            craftCoolantPaid = 0;
            inventory.getStackInSlot(0).shrink(recipe.inputCount());
            scaldingTank.fill(new FluidStack(AtomicForge.SCALDING_WATER.get(), recipe.coolant()),
                    IFluidHandler.FluidAction.EXECUTE);
            addToSlot(2, new ItemStack(recipe.output(), recipe.outputCount()));
            addToSlot(3, new ItemStack(AtomicForge.RADIOACTIVE_WASTE.get()));
        }
        if (tickCount % 20 == 0) setChanged();
    }

    private void addToSlot(int slot, ItemStack stack) {
        ItemStack existing = inventory.getStackInSlot(slot);
        if (existing.isEmpty()) inventory.setStackInSlot(slot, stack);
        else existing.grow(stack.getCount());
        setChanged();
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
            if (!sideAllowed(dir)) continue;
            MachineBlockEntity other = neighbor(dir);
            if (other == null) continue;
            if (other.kind == MachineKind.COOLING_TANK) transfer(coolantTank, other.storageTank, 100);
            else if (other.kind == MachineKind.CONTROLLER) transfer(coolantTank, other.coolantTank, 100);
            else if (other.kind == MachineKind.INPUT_PORT) transfer(coolantTank, other.coolantTank, 100);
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
        // Pause, never reset: water/steam paid at job start stay paid.
        if (!ready) return;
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
        if (yield == 0 || space < yield) return; // pause, keep progress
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

    // Water Pump: sits beside water (source blocks are not consumed, so
    // a river / infinite source feeds it forever) and pushes water into
    // neighbouring machines. No power needed yet - power design is open.
    private void tickWaterPump() {
        if (level == null) return;
        boolean besideWater = false;
        for (Direction dir : Direction.values()) {
            if (level.getFluidState(worldPosition.relative(dir)).isSource()
                    && level.getFluidState(worldPosition.relative(dir)).is(Fluids.WATER)) {
                besideWater = true;
                break;
            }
        }
        boolean powered = energy >= 5;
        if (besideWater && powered && waterTank.getFluidAmount() < waterTank.getCapacity()) {
            energy -= 5;
            waterTank.fill(new FluidStack(Fluids.WATER, 250),
                    IFluidHandler.FluidAction.EXECUTE);
            if (tickCount % 20 == 0) setChanged();
        }
        drainTankToBucket(0, 1, waterTank);
        for (Direction dir : Direction.values()) {
            if (!sideAllowed(dir)) continue;
            MachineBlockEntity other = neighbor(dir);
            if (other == null) continue;
            if (other.kind == MachineKind.BOILER || other.kind == MachineKind.CHILLER) {
                transfer(waterTank, other.waterTank, 200);
            } else if (other.kind == MachineKind.COOLING_TANK) {
                transfer(waterTank, other.storageTank, 200);
            }
        }
    }

    // Heat Generator: adjacent lava gives slow free FE, a lava bucket
    // burns fast for much more. Pushes FE to neighbours / cables / any
    // FE pipe (Pipez, Mekanism) through the energy capability.
    private void tickHeatGenerator() {
        if (level == null) return;
        boolean besideLava = false;
        for (Direction dir : Direction.values()) {
            var fluid = level.getFluidState(worldPosition.relative(dir));
            if (fluid.isSource() && fluid.is(net.minecraft.world.level.material.Fluids.LAVA)) {
                besideLava = true;
                break;
            }
        }
        if (burnTicks <= 0 && energy < energyCap()) {
            ItemStack stack = inventory.getStackInSlot(0);
            if (stack.is(Items.LAVA_BUCKET)) {
                inventory.setStackInSlot(0, new ItemStack(Items.BUCKET));
                burnTicks = 250;
                setChanged();
            }
        }
        int rate = burnTicks > 0 ? 80 : besideLava ? 20 : 0;
        if (burnTicks > 0 && energy < energyCap()) burnTicks--;
        if (rate > 0 && energy < energyCap()) {
            energy = Math.min(energyCap(), energy + rate);
            if (tickCount % 20 == 0) setChanged();
        }
        pushEnergy(400);
    }

    private void tickInputPort() {
        ItemStack stack = inventory.getStackInSlot(0);
        if (stack.isEmpty()) return;
        for (Direction dir : Direction.values()) {
            if (!sideAllowed(dir)) continue;
            MachineBlockEntity other = neighbor(dir);
            if (other == null || other.kind == MachineKind.INPUT_PORT
                    || other.kind == MachineKind.OUTPUT_PORT || other.kind == MachineKind.PIPE) continue;
            IItemHandler handler = other.itemHandler();
            if (handler == null) continue;
            ItemStack remainder = ItemHandlerHelper.insertItem(handler, stack.copy(), false);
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
                case COOLING_TANK, FLUID_OUTPUT_PORT, WATER_PUMP -> new int[]{1};
                case WASTE_BIN -> new int[]{0, 1, 2, 3, 4, 5, 6, 7, 8};
                default -> new int[0];
            };
            IItemHandler handler = other.itemHandler();
            if (handler == null) continue;
            for (int slot : slots) {
                ItemStack pulled = handler.extractItem(slot, 64, false);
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
        tag.putBoolean("ringManualOff", ringManualOff);
        tag.putInt("energy", energy);
        tag.putInt("burnTicks", burnTicks);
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
        ringManualOff = tag.getBoolean("ringManualOff");
        energy = tag.getInt("energy");
        burnTicks = tag.getInt("burnTicks");
    }
}
