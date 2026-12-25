package com.arzh.atomicforge.pipe;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;

public class PipeWrenchItem extends Item {
    public PipeWrenchItem(Properties props) { super(props); }

    /** Lets sneak-clicks reach the pipe. */
    @Override public boolean doesSneakBypassUse(ItemStack stack, LevelReader level,
            BlockPos pos, Player player) {
        return true;
    }
}
