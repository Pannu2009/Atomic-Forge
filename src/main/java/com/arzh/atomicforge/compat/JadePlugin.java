package com.arzh.atomicforge.compat;

import com.arzh.atomicforge.AtomicForge;
import com.arzh.atomicforge.MachineBlock;
import com.arzh.atomicforge.MachineBlockEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

// Optional Jade hookup: only loaded by Jade when Jade is installed.
@WailaPlugin
public class JadePlugin implements IWailaPlugin {
    public static final ResourceLocation MACHINE =
            ResourceLocation.fromNamespaceAndPath(AtomicForge.ID, "machine");

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(MachineProvider.INSTANCE, MachineBlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(MachineProvider.INSTANCE, MachineBlock.class);
    }

    public enum MachineProvider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof MachineBlockEntity machine)) return;
            data.putInt("steam", machine.steam);
            data.putInt("steamCap", machine.kind.steamCap);
            data.putInt("progress", machine.progress);
            data.putInt("maxProgress", machine.maxProgress);
            data.putInt("ring", machine.ringSize);
            data.putInt("coolant", machine.coolantTank.getFluidAmount());
            data.putInt("coolantCode", MachineBlockEntity.fluidCode(machine.coolantTank));
            data.putInt("water", machine.waterTank.getFluidAmount());
            data.putInt("scalding", machine.scaldingTank.getFluidAmount());
            data.putInt("storage", machine.storageTank.getFluidAmount());
            data.putInt("storageCap", machine.storageTank.getCapacity());
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (data.isEmpty()) return;
            if (data.getInt("steamCap") > 0) {
                tooltip.add(Component.literal("Steam: " + data.getInt("steam")
                        + " / " + data.getInt("steamCap")));
            }
            if (data.getInt("ring") > 0) {
                tooltip.add(Component.literal("Ring: " + data.getInt("ring")
                        + "x" + data.getInt("ring")));
            }
            int coolant = data.getInt("coolant");
            if (coolant > 0) {
                String name = data.getInt("coolantCode") == 2 ? "Ice Water" : "Cold Water";
                tooltip.add(Component.literal(name + ": " + coolant + " mB"));
            }
            if (data.getInt("water") > 0) {
                tooltip.add(Component.literal("Water: " + data.getInt("water") + " mB"));
            }
            if (data.getInt("scalding") > 0) {
                tooltip.add(Component.literal("Scalding Water: " + data.getInt("scalding") + " mB"));
            }
            if (data.getInt("storage") > 0) {
                tooltip.add(Component.literal("Stored: " + data.getInt("storage")
                        + " / " + data.getInt("storageCap") + " mB"));
            }
            int progress = data.getInt("progress");
            int max = data.getInt("maxProgress");
            if (progress > 0 && max > 0) {
                tooltip.add(Component.literal("Progress: " + (progress * 100 / max) + "%"));
            }
        }

        @Override
        public ResourceLocation getUid() {
            return MACHINE;
        }
    }
}
