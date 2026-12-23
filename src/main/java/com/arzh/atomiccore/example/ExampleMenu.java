package com.arzh.atomiccore.example;
import com.arzh.atomiccore.AtomicCore;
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
public class ExampleMenu extends AbstractContainerMenu {
    @Nullable public final ExampleControllerBlockEntity machine;
    public final ContainerData data;
    public ExampleMenu(int id,Inventory inv,BlockPos pos){
        super(AtomicCore.EXAMPLE_MENU.get(),id);
        machine=inv.player.level().getBlockEntity(pos) instanceof ExampleControllerBlockEntity m?m:null;
        data=machine!=null?machine.data:new SimpleContainerData(9);addSlots(inv);addDataSlots(data);}
    public ExampleMenu(int id,Inventory inv,ExampleControllerBlockEntity m){
        super(AtomicCore.EXAMPLE_MENU.get(),id);machine=m;data=m.data;addSlots(inv);addDataSlots(data);}
    private void addSlots(Inventory inv){
        if(machine!=null){addSlot(new SlotItemHandler(machine.inventory,0,56,40));
            addSlot(new SlotItemHandler(machine.inventory,1,116,40));}
        for(int r=0;r<3;r++)for(int c=0;c<9;c++)addSlot(new Slot(inv,c+r*9+9,8+c*18,84+r*18));
        for(int c=0;c<9;c++)addSlot(new Slot(inv,c,8+c*18,142));
    }
    @Override public ItemStack quickMoveStack(Player p,int i){return ItemStack.EMPTY;}
    @Override public boolean stillValid(Player p){return true;}
}
