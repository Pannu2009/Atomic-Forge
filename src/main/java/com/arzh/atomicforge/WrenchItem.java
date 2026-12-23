package com.arzh.atomicforge;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

public class WrenchItem extends Item {
    public WrenchItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getLevel().getBlockEntity(context.getClickedPos())
                instanceof MachineBlockEntity machine) {
            if (!context.getLevel().isClientSide && context.getPlayer() != null) {
                machine.cycleMode();
                context.getPlayer().displayClientMessage(
                        Component.literal("Atomic Forge mode: " + machine.modeName()), true);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }
}
