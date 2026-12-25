package com.arzh.atomicforge.menu;
import com.arzh.atomicforge.AtomicForge;
import com.arzh.atomicforge.blockentity.AcceleratorControllerBlockEntity;
import com.arzh.atomicforge.machine.GuiEncoding;
import com.arzh.atomicforge.registry.ModRegistries;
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
 * Controller menu: synced info data plus real slots — 2 input slots
 * (valid ingredients only, take back out any time to clear a jam),
 * 2 take-only output slots, and the player inventory with shift-click.
 * Client uses a SimpleContainerData cache that DataSlot sync writes into;
 * server reads live controller values.
 * Slot layout must match AcceleratorScreen coordinates.
 */
public class AcceleratorMenu extends AbstractContainerMenu {
    public final ContainerData data;
    private final BlockPos pos;
    private final AcceleratorControllerBlockEntity controller;
    public static final int INPUT_X = 196, INPUT_Y = 36;
    public static final int OUTPUT_X = 196, OUTPUT_Y = 92;
    public static final int PLAYER_X = 43, PLAYER_Y = 155;
    public AcceleratorMenu(int id, Inventory inv, BlockPos pos) {
        super(ModRegistries.ACCELERATOR_MENU.get(), id);
        this.pos = pos;
        AcceleratorControllerBlockEntity be =
            inv.player.level().isLoaded(pos)
            && inv.player.level().getBlockEntity(pos)
                instanceof AcceleratorControllerBlockEntity c ? c : null;
        controller = be;
        data = inv.player.level().isClientSide || be == null
            ? new SimpleContainerData(GuiEncoding.COUNT) : be.guiData;
        addSlots(inv, be != null ? be.inventory : new ItemStackHandler(4));
        addDataSlots(data);
    }
    public AcceleratorMenu(int id, Inventory inv, AcceleratorControllerBlockEntity be) {
        super(ModRegistries.ACCELERATOR_MENU.get(), id);
        this.pos = be.getBlockPos();
        controller = be;
        data = be.guiData;
        addSlots(inv, be.inventory);
        addDataSlots(data);
    }
    public BlockPos pos() { return pos; }
    public AcceleratorControllerBlockEntity controller() { return controller; }
    private void addSlots(Inventory inv, IItemHandler machine) {
        for (int i = 0; i < 2; i++)
            addSlot(new SlotItemHandler(machine, i, INPUT_X + i * 18, INPUT_Y) {
                @Override public boolean mayPlace(ItemStack stack) {
                    return AtomicForge.validInput(inv.player.level(), stack);
                }
                @Override public boolean mayPickup(Player player) {
                    // Ingredients of the running recipe stay locked in;
                    // anything else can be taken back before processing.
                    return controller == null
                        || !controller.isInputLocked(getItem());
                }
            });
        for (int i = 0; i < 2; i++)
            addSlot(new SlotItemHandler(machine, 2 + i, OUTPUT_X + i * 18, OUTPUT_Y) {
                @Override public boolean mayPlace(ItemStack stack) { return false; }
            });
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++)
                addSlot(new Slot(inv, col + row * 9 + 9,
                    PLAYER_X + col * 18, PLAYER_Y + row * 18));
        for (int col = 0; col < 9; col++)
            addSlot(new Slot(inv, col, PLAYER_X + col * 18, PLAYER_Y + 58));
    }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if(index<0||index>=slots.size())return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if(!slot.mayPickup(player))return ItemStack.EMPTY;
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index < 4) {
            // Machine -> player inventory.
            if (!moveItemStackTo(stack, 4, slots.size(), true))
                return ItemStack.EMPTY;
        } else if (AtomicForge.validInput(player.level(), stack)) {
            // Player -> input slots only.
            if (!moveItemStackTo(stack, 0, 2, false))
                return ItemStack.EMPTY;
        } else {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return original;
    }
    @Override public boolean stillValid(Player p) {
        return controller!=null && !controller.isRemoved() && p.level()==controller.getLevel()
            && p.level().isLoaded(pos)
            && p.level().getBlockEntity(pos)==controller
            && p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64;
    }
}
