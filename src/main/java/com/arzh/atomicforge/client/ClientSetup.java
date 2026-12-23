package com.arzh.atomicforge.client;

import com.arzh.atomicforge.AtomicForge;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

@EventBusSubscriber(modid = AtomicForge.ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {
    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(AtomicForge.MACHINE_MENU.get(), MachineScreen::new);
    }

    private static IClientFluidTypeExtensions tinted(int tint) {
        return new IClientFluidTypeExtensions() {
            @Override public ResourceLocation getStillTexture() {
                return ResourceLocation.withDefaultNamespace("block/water_still");
            }
            @Override public ResourceLocation getFlowingTexture() {
                return ResourceLocation.withDefaultNamespace("block/water_flow");
            }
            @Override public int getTintColor() { return tint; }
        };
    }

    @SubscribeEvent
    public static void registerFluidExtensions(RegisterClientExtensionsEvent event) {
        event.registerFluidType(tinted(0xFF7FD4FF), AtomicForge.COLD_WATER_TYPE.get());
        event.registerFluidType(tinted(0xFFBFEFFF), AtomicForge.ICE_WATER_TYPE.get());
        event.registerFluidType(tinted(0xFFFF9A3C), AtomicForge.SCALDING_WATER_TYPE.get());
        event.registerFluidType(tinted(0xFFE8F2F8), AtomicForge.STEAM_TYPE.get());
    }
}
