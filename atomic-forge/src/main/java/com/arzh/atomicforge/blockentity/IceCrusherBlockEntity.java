package com.arzh.atomicforge.blockentity;
import com.arzh.atomicforge.machine.MachineKind;
import com.arzh.atomicforge.machine.Phase7Fluids;
import com.arzh.atomicforge.machine.Phase7Logic;
import com.arzh.atomicforge.registry.Phase7Registries;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
/** FE + ice/packed/blue ice -> 24/48/64 crushed ice over 40 ticks.
 *  The input stack is only consumed on completion; swapping it
 *  mid-crush resets progress (tracked by item identity). */
public class IceCrusherBlockEntity extends SimpleMachineBlockEntity {
    private Item activeInput = null;
    public IceCrusherBlockEntity(BlockPos pos, BlockState state) {
        super(Phase7Registries.ICE_CRUSHER_BE.get(), pos, state,
            MachineKind.ICE_CRUSHER);
    }
    @Override protected void machineTick(Level level, BlockPos pos,
            BlockState state) {
        rateDisplay = Phase7Logic.CRUSHER_FE_PER_TICK;
        Item crushed = Phase7Fluids.crushedIce();
        if (crushed == null) {
            status = Phase7Logic.Status.MISSING_ITEM;
            return;
        }
        ItemStack input = inventory.getStackInSlot(SLOT_IN);
        int yield = Phase7Logic.crushYield(input);
        if (yield == 0 || input.getItem() != activeInput) {
            if (input.getItem() != activeInput) progress = 0;
            activeInput = yield == 0 ? null : input.getItem();
        }
        boolean outputFits = yield > 0
            && outputFits(new ItemStack(crushed, yield));
        status = Phase7Logic.batchGate(yield > 0,
            energy.getEnergyStored() >= Phase7Logic.CRUSHER_FE_PER_TICK,
            outputFits);
        if (status != Phase7Logic.Status.RUNNING) return;
        energy.consume(Phase7Logic.CRUSHER_FE_PER_TICK);
        progressMax = Phase7Logic.CRUSHER_TICKS;
        if (++progress >= progressMax) {
            progress = 0;
            inventory.extractItem(SLOT_IN, 1, false);
            insertOutput(new ItemStack(crushed, yield));
        }
        setChanged();
    }
    @Override protected void saveExtra(net.minecraft.nbt.CompoundTag t,net.minecraft.core.HolderLookup.Provider p){t.putString("activeInput",activeInput==null?"":net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(activeInput).toString());}
    @Override protected void loadExtra(net.minecraft.nbt.CompoundTag t,net.minecraft.core.HolderLookup.Provider p){String id=t.getString("activeInput");activeInput=id.isEmpty()?null:net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.tryParse(id));}
}
