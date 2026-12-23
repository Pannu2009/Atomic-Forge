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
        this.data = machine != null ? machine.data : new SimpleContainerData(12);
        this.machineSlots = machine != null ? machine.kind.slots : 0;
        addSlots(inv);
        addDataSlots(data);
    }

    public MachineMenu(int id, Inventory inv, MachineBlockEntity machine) {
        super(AtomicForge.MACHINE_MENU.get(), id);
        this.machine = machine;
        this.data = machine.data;
        this.machineSlots = machine.kind.slots;
        addSlots(inv);
        addDataSlots(data);
    }

    private void addSlots(Inventory inv) {
        if (machine != null) {
            int startX = 88 - machineSlots * 9;
            for (int i = 0; i < machineSlots; i++) {
                addSlot(new SlotItemHandler(machine.inventory, i, startX + i * 18, 35));
            }
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inv, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inv, col, 8 + col * 18, 142));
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
