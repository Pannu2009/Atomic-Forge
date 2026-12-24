package com.arzh.atomicforge.menu;
import com.arzh.atomicforge.blockentity.SimpleMachineBlockEntity;
import com.arzh.atomicforge.machine.MachineKind;
import com.arzh.atomicforge.machine.Phase7Logic;
import com.arzh.atomicforge.registry.Phase7Registries;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
/**
 * One menu for all Phase 7 machines, vanilla 176x166 layout:
 * input slot (62,35), output slot (98,35), player inventory at
 * (8,84), hotbar at (8,142). Kinds without a slot still get the
 * slot object (mayPlace/mayPickup false, screen draws no frame)
 * so slot indices and shift-click ranges never change per kind.
 * Slot layout must match SimpleMachineScreen coordinates.
 */
public class SimpleMachineMenu extends AbstractContainerMenu {
    public static final int INPUT_X = 62, INPUT_Y = 35;
    public static final int OUTPUT_X = 98, OUTPUT_Y = 35;
    public static final int PLAYER_X = 8, PLAYER_Y = 84;
    public final ContainerData data;
    public final MachineKind kind;
    private final BlockPos pos;
    private final SimpleMachineBlockEntity machine;
    /** Client / network constructor (block pos from openMenu buf). */
    public SimpleMachineMenu(int id, Inventory inv, BlockPos pos) {
        super(Phase7Registries.SIMPLE_MACHINE_MENU.get(), id);
        this.pos = pos;
        SimpleMachineBlockEntity be = inv.player.level()
            .getBlockEntity(pos) instanceof SimpleMachineBlockEntity m
            ? m : null;
        machine = be;
        kind = be != null ? be.kind : MachineKind.CHILLER;
        data = inv.player.level().isClientSide || be == null
            ? new SimpleContainerData(13) : be.guiData;
        addSlots(inv, be != null ? be.inventory : new ItemStackHandler(2));
        addDataSlots(data);
    }
    /** Server constructor from the block entity. */
    public SimpleMachineMenu(int id, Inventory inv,
            SimpleMachineBlockEntity be) {
        super(Phase7Registries.SIMPLE_MACHINE_MENU.get(), id);
        this.pos = be.getBlockPos();
        machine = be;
        kind = be.kind;
        data = be.guiData;
        addSlots(inv, be.inventory);
        addDataSlots(data);
    }
    public BlockPos pos() { return pos; }
    public SimpleMachineBlockEntity machine() { return machine; }
    private void addSlots(Inventory inv, IItemHandler machineInv) {
        addSlot(new SlotItemHandler(machineInv,
                SimpleMachineBlockEntity.SLOT_IN, INPUT_X, INPUT_Y) {
            @Override public boolean mayPlace(ItemStack stack) {
                return kind.hasInputSlot
                    && Phase7Logic.validInput(kind, stack);
            }
            @Override public boolean mayPickup(Player player) {
                return kind.hasInputSlot;
            }
        });
        addSlot(new SlotItemHandler(machineInv,
                SimpleMachineBlockEntity.SLOT_OUT, OUTPUT_X, OUTPUT_Y) {
            @Override public boolean mayPlace(ItemStack stack) {
                return false;
            }
            @Override public boolean mayPickup(Player player) {
                return kind.hasOutputSlot;
            }
        });
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++)
                addSlot(new Slot(inv, col + row * 9 + 9,
                    PLAYER_X + col * 18, PLAYER_Y + row * 18));
        for (int col = 0; col < 9; col++)
            addSlot(new Slot(inv, col, PLAYER_X + col * 18,
                PLAYER_Y + 58));
    }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if(index<0||index>=slots.size())return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if(!slot.mayPickup(player))return ItemStack.EMPTY;
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index < 2) {
            if (!moveItemStackTo(stack, 2, slots.size(), true))
                return ItemStack.EMPTY;
        } else if (kind.hasInputSlot
                && Phase7Logic.validInput(kind, stack)) {
            if (!moveItemStackTo(stack, 0, 1, false))
                return ItemStack.EMPTY;
        } else {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return original;
    }
    @Override public boolean stillValid(Player player) {
        return machine!=null && !machine.isRemoved() && player.level()==machine.getLevel()
            && player.level().getBlockEntity(pos)==machine
            && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64;
    }
}
