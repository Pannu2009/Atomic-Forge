package com.arzh.atomicforge;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

public class MachineMenu extends AbstractContainerMenu {
    @Nullable
    public final MachineBlockEntity machine;
    public final ContainerData data;
    private final int machineSlots;

    public MachineMenu(int id, Inventory inv, BlockPos pos) {
        super(AtomicForge.MACHINE_MENU.get(), id);
        this.machine = inv.player.level().getBlockEntity(pos) instanceof MachineBlockEntity m ? m : null;
        this.data = machine != null ? machine.data : new SimpleContainerData(16);
        // Controller GUI is info-only: no item slots, no player inventory.
        // Items move through ring ports / pipes instead.
        this.machineSlots = machine != null && machine.kind != MachineKind.CONTROLLER
                ? machine.kind.slots : 0;
        addSlots(inv);
        addDataSlots(data);
    }

    public MachineMenu(int id, Inventory inv, MachineBlockEntity machine) {
        super(AtomicForge.MACHINE_MENU.get(), id);
        this.machine = machine;
        this.data = machine.data;
        this.machineSlots = machine.kind != MachineKind.CONTROLLER ? machine.kind.slots : 0;
        addSlots(inv);
        addDataSlots(data);
    }

    // Slot positions match MachineScreen's 196x202 layout exactly.
    // Inputs sit left of the progress arrow, outputs right of it.
    public static int[][] slotPositions(MachineKind kind) {
        return switch (kind) {
            case BOILER -> new int[][]{{58, 56}, {120, 56}};
            case CONTROLLER -> new int[][]{{52, 42}, {52, 70}, {126, 42}, {126, 70}};
            case CHILLER -> new int[][]{{52, 42}, {52, 70}, {126, 42}, {126, 70}};
            case CRUSHER -> new int[][]{{52, 56}, {120, 42}, {120, 70}};
            case COOLING_TANK -> new int[][]{{58, 42}, {58, 70}, {126, 56}};
            case FLUID_OUTPUT_PORT, WATER_PUMP -> new int[][]{{58, 56}, {120, 56}};
            case WASTE_BIN -> new int[][]{
                    {70, 38}, {88, 38}, {106, 38},
                    {70, 56}, {88, 56}, {106, 56},
                    {70, 74}, {88, 74}, {106, 74}};
            case INPUT_PORT, OUTPUT_PORT, HEAT_GENERATOR -> new int[][]{{89, 56}};
            case FE_CABLE -> new int[0][];
            case PIPE -> new int[0][];
        };
    }

    private void addSlots(Inventory inv) {
        if (machine != null && machine.kind == MachineKind.CONTROLLER) {
            return;
        }
        if (machine != null) {
            int[][] positions = slotPositions(machine.kind);
            for (int i = 0; i < machineSlots && i < positions.length; i++) {
                addSlot(new SlotItemHandler(machine.inventory, i, positions[i][0], positions[i][1]));
            }
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inv, col + row * 9 + 9, 17 + col * 18, 122 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inv, col, 17 + col * 18, 180));
        }
    }

    public int steam() { return data.get(0); }
    public int progress() { return data.get(1); }
    public int maxProgress() { return Math.max(1, data.get(2)); }
    public int ringSize() { return data.get(3); }
    public int mode() { return data.get(4); }
    public int water() { return data.get(5); }
    public int coolant() { return data.get(6); }
    public int coolantCode() { return data.get(7); }
    public int scalding() { return data.get(8); }
    public int storage() { return data.get(9); }
    public int storageCap() { return Math.max(1, data.get(10)); }
    public int charge() { return data.get(11); }
    public int energy() { return data.get(12); }
    public int energyCap() { return Math.max(1, data.get(13)); }
    public int storageCode() { return data.get(14); }
    public int ports() { return data.get(15); }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < machineSlots) {
            if (!moveItemStackTo(stack, machineSlots, slots.size(), true)) return ItemStack.EMPTY;
        } else {
            if (!moveItemStackTo(stack, 0, machineSlots, false)) return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        if (machine == null || machine.getLevel() == null) return false;
        return machine.getLevel().getBlockEntity(machine.getBlockPos()) == machine
                && player.distanceToSqr(
                        machine.getBlockPos().getX() + 0.5,
                        machine.getBlockPos().getY() + 0.5,
                        machine.getBlockPos().getZ() + 0.5) < 64.0;
    }
}
