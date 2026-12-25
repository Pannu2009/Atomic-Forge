package com.arzh.atomicforge.pipe;

import net.minecraft.world.item.Item;

public class PipeUpgradeItem extends Item {
    public final PipeTier tier;
    public PipeUpgradeItem(PipeTier tier, Properties props) {
        super(props);
        this.tier = tier;
    }
}
