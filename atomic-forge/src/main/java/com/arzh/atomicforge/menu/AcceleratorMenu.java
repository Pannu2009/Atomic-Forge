package com.arzh.atomicforge.menu;
import com.arzh.atomicforge.blockentity.AcceleratorControllerBlockEntity;
import com.arzh.atomicforge.machine.GuiEncoding;
import com.arzh.atomicforge.registry.ModRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
/** Info-only controller menu: no slots, synced ContainerData only.
 *  Client uses a SimpleContainerData cache that DataSlot sync writes into;
 *  server reads live controller values. (Phase 2 shared the controller's
 *  ContainerData on the client, whose set() dropped synced values.) */
public class AcceleratorMenu extends AbstractContainerMenu {
    public final ContainerData data;
    private final BlockPos pos;
    public AcceleratorMenu(int id, Inventory inv, BlockPos pos) {
        super(ModRegistries.ACCELERATOR_MENU.get(), id);
        this.pos = pos;
        AcceleratorControllerBlockEntity be =
            inv.player.level().getBlockEntity(pos)
                instanceof AcceleratorControllerBlockEntity c ? c : null;
        data = inv.player.level().isClientSide || be == null
            ? new SimpleContainerData(GuiEncoding.COUNT) : be.guiData;
        addDataSlots(data);
    }
    public AcceleratorMenu(int id, Inventory inv, AcceleratorControllerBlockEntity be) {
        super(ModRegistries.ACCELERATOR_MENU.get(), id);
        this.pos = be.getBlockPos();
        data = be.guiData;
        addDataSlots(data);
    }
    @Override public ItemStack quickMoveStack(Player p, int i) { return ItemStack.EMPTY; }
    @Override public boolean stillValid(Player p) {
        return p.level().getBlockEntity(pos) instanceof AcceleratorControllerBlockEntity
            && p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 256;
    }
}
