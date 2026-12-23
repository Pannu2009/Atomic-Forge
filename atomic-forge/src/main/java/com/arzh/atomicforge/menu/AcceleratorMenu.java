package com.arzh.atomicforge.menu;
import com.arzh.atomicforge.blockentity.AcceleratorControllerBlockEntity;
import com.arzh.atomicforge.registry.ModRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
/** Info-only controller menu: no slots, synced ContainerData only. */
public class AcceleratorMenu extends AbstractContainerMenu {
    public final ContainerData data;
    public AcceleratorMenu(int id, Inventory inv, BlockPos pos) {
        super(ModRegistries.ACCELERATOR_MENU.get(), id);
        AcceleratorControllerBlockEntity be =
            inv.player.level().getBlockEntity(pos)
                instanceof AcceleratorControllerBlockEntity c ? c : null;
        data = be != null ? be.guiData : new SimpleContainerData(16);
        addDataSlots(data);
    }
    public AcceleratorMenu(int id, Inventory inv, AcceleratorControllerBlockEntity be) {
        super(ModRegistries.ACCELERATOR_MENU.get(), id);
        data = be.guiData;
        addDataSlots(data);
    }
    @Override public ItemStack quickMoveStack(Player p, int i) { return ItemStack.EMPTY; }
    @Override public boolean stillValid(Player p) { return true; }
}
