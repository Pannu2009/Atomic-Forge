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
            // Actual stored values straight from the block entity.
            data.putString("kind", machine.kind.name());
            data.putInt("steam", machine.steam);
            data.putInt("steamCap", machine.kind.steamCap);
            data.putInt("progress", machine.progress);
            data.putInt("maxProgress", machine.maxProgress);
            data.putInt("ring", machine.ringSize);
            data.putInt("ports", machine.ringPorts.size());
            data.putInt("maxPorts", machine.ringSize >= 7
                    ? MachineBlockEntity.maxPorts(machine.ringSize) : 0);
            data.putInt("coolant", machine.coolantTank.getFluidAmount());
            data.putInt("coolantCode", MachineBlockEntity.fluidCode(machine.coolantTank));
            data.putInt("water", machine.waterTank.getFluidAmount());
            data.putInt("scalding", machine.scaldingTank.getFluidAmount());
            data.putInt("storage", machine.storageTank.getFluidAmount());
            data.putInt("storageCap", machine.storageTank.getCapacity());
            data.putInt("storageCode", MachineBlockEntity.fluidCode(machine.storageTank));
            data.putInt("energy", machine.energy);
            data.putInt("energyCap", machine.energyCap());
            data.putInt("charge", machine.coolantCharge);
            data.putInt("fuel", machine.fuel);
            data.putString("mode", machine.modeName());
        }

        private static String fluidName(int code) {
            return switch (code) {
                case 1 -> "Cold Water";
                case 2 -> "Ice Water";
                case 3 -> "Scalding Water";
                case 4 -> "Water";
                case 5 -> "Steam";
                default -> "Fluid";
            };
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (data.isEmpty()) return;
            String kind = data.getString("kind");
            if (data.getInt("steamCap") > 0) {
                tooltip.add(Component.literal("Steam: " + data.getInt("steam")
                        + " / " + data.getInt("steamCap")));
            }
            if (kind.equals("CONTROLLER")) {
                tooltip.add(Component.literal(data.getInt("ring") >= 7
                        ? "Ring: " + data.getInt("ring") + "x" + data.getInt("ring")
                                + "  Ports: " + data.getInt("ports")
                                + " / " + data.getInt("maxPorts")
                        : "No ring formed"));
            }
            if (kind.equals("BOILER") || kind.equals("CHILLER") || kind.equals("WATER_PUMP")) {
                tooltip.add(Component.literal("Water: " + data.getInt("water") + " mB"));
            }
            if (kind.equals("CONTROLLER") || kind.equals("CHILLER") || kind.equals("INPUT_PORT")) {
                tooltip.add(Component.literal(fluidName(data.getInt("coolantCode"))
                        + ": " + data.getInt("coolant") + " mB"));
            }
            if (kind.equals("CONTROLLER") || kind.equals("FLUID_OUTPUT_PORT")
                    || kind.equals("OUTPUT_PORT")) {
                tooltip.add(Component.literal("Scalding Water: "
                        + data.getInt("scalding") + " mB"));
            }
            if (kind.equals("COOLING_TANK")) {
                tooltip.add(Component.literal(fluidName(data.getInt("storageCode")) + ": "
                        + data.getInt("storage") + " / " + data.getInt("storageCap") + " mB"));
            }
            if (data.getInt("energyCap") > 0) {
                tooltip.add(Component.literal("FE: " + data.getInt("energy")
                        + " / " + data.getInt("energyCap")));
            }
            if (kind.equals("CHILLER") && data.getInt("charge") > 0) {
                tooltip.add(Component.literal("Coolant charge: " + data.getInt("charge")));
            }
            if (!kind.equals("PIPE")) {
                tooltip.add(Component.literal("Works on: " + data.getString("mode")));
            } else {
                tooltip.add(Component.literal("Mode: " + data.getString("mode")));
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
