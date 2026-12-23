package com.arzh.atomicforge;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

public class MachineBlockEntity extends BlockEntity {
    public static final int MAX_RING_SIZE = 16;
    public static final int COAL_PER_DIAMOND = 8;
    public static final int STEAM_PER_DIAMOND = 4000;

    public final MachineKind kind;
    public final ItemStackHandler inventory;
    public int steam;
    public int water;
    public int fuel;
    public int progress;
    public int maxProgress = 600;
    public int ringSize;
    public int mode;
    private int tickCount;

    public final ContainerData data = new ContainerData() {
        @Override public int get(int index) {
            return switch (index) {
                case 0 -> steam;
                case 1 -> progress;
                case 2 -> maxProgress;
                case 3 -> ringSize;
                case 4 -> mode;
                case 5 -> water;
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
                case 5 -> water = value;
                default -> { }
            }
        }
        @Override public int getCount() { return 6; }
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

    public static boolean validSlot(MachineKind kind, int slot, ItemStack stack) {
        return switch (kind) {
            case BOILER -> slot == 0
                    ? stack.is(Items.COAL) || stack.is(Items.CHARCOAL)
                    : stack.is(Items.WATER_BUCKET);
            case CONTROLLER -> switch (slot) {
                case 0 -> stack.is(Items.COAL);
                case 1 -> stack.is(AtomicForge.COLD_WATER_BUCKET.get());
                default -> false;
            };
            case CHILLER -> switch (slot) {
                case 0 -> stack.is(Items.ICE) || stack.is(Items.PACKED_ICE);
                case 1 -> stack.is(Items.WATER_BUCKET);
                default -> false;
            };
            case WASTE_BIN -> stack.is(AtomicForge.RADIOACTIVE_WASTE.get());
            case INPUT_PORT, OUTPUT_PORT -> true;
            case PIPE -> false;
        };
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

    private void pushSteam(int amount, boolean toControllerOnly) {
        for (Direction dir : Direction.values()) {
            if (steam <= 0) return;
            if (kind == MachineKind.BOILER && !sideAllowed(dir)) continue;
            MachineBlockEntity other = neighbor(dir);
            if (other == null || other.kind.steamCap == 0) continue;
            if (toControllerOnly && other.kind != MachineKind.CONTROLLER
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
        ItemStack bucket = inventory.getStackInSlot(1);
        if (bucket.is(Items.WATER_BUCKET) && water <= 9000) {
            inventory.setStackInSlot(1, new ItemStack(Items.BUCKET));
            water += 1000;
            setChanged();
        }
        if (fuel <= 0 && water > 0) {
            ItemStack coal = inventory.getStackInSlot(0);
            if (!coal.isEmpty()) {
                coal.shrink(1);
                fuel = 1600;
                setChanged();
            }
        }
        if (fuel > 0 && water > 0 && steam < kind.steamCap) {
            fuel--;
            if (tickCount % 10 == 0) water--;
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
        for (int r = 3; r <= 7; r++) {
            boolean complete = true;
            for (int x = -r; x <= r && complete; x++) {
                for (int z = -r; z <= r; z++) {
                    if (Math.abs(x) != r && Math.abs(z) != r) continue;
                    if (!level.getBlockState(worldPosition.offset(x, 0, z))
                            .is(AtomicForge.ACCELERATOR_COIL.get())) {
                        complete = false;
                        break;
                    }
                }
            }
            if (complete) best = 2 * r + 1;
        }
        ringSize = best;
        return best;
    }

    private boolean canProcess() {
        return ringSize >= 7
                && inventory.getStackInSlot(0).getCount() >= COAL_PER_DIAMOND
                && inventory.getStackInSlot(1).is(AtomicForge.COLD_WATER_BUCKET.get())
                && (inventory.getStackInSlot(2).isEmpty()
                    || (inventory.getStackInSlot(2).is(Items.DIAMOND)
                        && inventory.getStackInSlot(2).getCount() < 64))
                && (inventory.getStackInSlot(3).isEmpty()
                    || (inventory.getStackInSlot(3).is(AtomicForge.RADIOACTIVE_WASTE.get())
                        && inventory.getStackInSlot(3).getCount() < 64));
    }

    private void tickController() {
        if (tickCount % 20 == 0) checkRing();
        maxProgress = ringSize >= 15 ? 200 : ringSize >= 11 ? 350 : 600;
        if (!canProcess()) {
            if (progress != 0) { progress = 0; setChanged(); }
            return;
        }
        int drain = Math.max(1, STEAM_PER_DIAMOND / maxProgress);
        if (steam < drain) return;
        steam -= drain;
        progress++;
        if (progress >= maxProgress) {
            progress = 0;
            inventory.getStackInSlot(0).shrink(COAL_PER_DIAMOND);
            inventory.setStackInSlot(1, new ItemStack(Items.BUCKET));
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

    private void tickChiller() {
        maxProgress = 100;
        boolean ready = !inventory.getStackInSlot(0).isEmpty()
                && inventory.getStackInSlot(1).is(Items.WATER_BUCKET)
                && inventory.getStackInSlot(2).isEmpty();
        if (!ready) {
            if (progress != 0) { progress = 0; setChanged(); }
            return;
        }
        progress++;
        if (progress >= maxProgress) {
            progress = 0;
            inventory.getStackInSlot(0).shrink(1);
            inventory.setStackInSlot(1, ItemStack.EMPTY);
            inventory.setStackInSlot(2, new ItemStack(AtomicForge.COLD_WATER_BUCKET.get()));
        }
        if (tickCount % 20 == 0) setChanged();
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
                case CHILLER -> new int[]{2};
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
        tag.putInt("steam", steam);
        tag.putInt("water", water);
        tag.putInt("fuel", fuel);
        tag.putInt("progress", progress);
        tag.putInt("ring", ringSize);
        tag.putInt("mode", mode);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        if (tag.contains("inv")) inventory.deserializeNBT(provider, tag.getCompound("inv"));
        steam = tag.getInt("steam");
        water = tag.getInt("water");
        fuel = tag.getInt("fuel");
        progress = tag.getInt("progress");
        ringSize = tag.getInt("ring");
        mode = tag.getInt("mode");
    }
}
