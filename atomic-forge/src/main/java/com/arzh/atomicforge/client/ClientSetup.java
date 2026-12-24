package com.arzh.atomicforge.client;
import com.arzh.atomicforge.AtomicForge;
import com.arzh.atomicforge.registry.ModRegistries;
import com.arzh.atomicforge.registry.Phase7Registries;
import com.arzh.atomicforge.fluid.ThermalFluids;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
@EventBusSubscriber(modid = AtomicForge.ID, bus = EventBusSubscriber.Bus.MOD,
    value = Dist.CLIENT)
public final class ClientSetup {
    @SubscribeEvent public static void screens(RegisterMenuScreensEvent e) {
        e.register(ModRegistries.ACCELERATOR_MENU.get(), AcceleratorScreen::new);
        e.register(Phase7Registries.SIMPLE_MACHINE_MENU.get(), SimpleMachineScreen::new);
    }
    @SubscribeEvent public static void renderers(
            EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(ModRegistries.CONTROLLER_BE.get(),
            HologramRenderer::new);
    }
    @SubscribeEvent public static void clientSetup(FMLClientSetupEvent e) {
        NeoForge.EVENT_BUS.addListener(BlueprintPreviewRenderer::onRenderStage);
    }
    @SubscribeEvent public static void fluidExtensions(RegisterClientExtensionsEvent e) {
        e.registerFluidType(ext("cold_water",0xFF7FD4FF), ThermalFluids.COLD_TYPE.get());
        e.registerFluidType(ext("ice_water",0xFFBFEFFF), ThermalFluids.ICE_TYPE.get());
        e.registerFluidType(ext("scalding_water",0xFFFFB37F), ThermalFluids.SCALDING_TYPE.get());
        e.registerFluidType(ext("steam",0xFFE8F4F8), ThermalFluids.STEAM_TYPE.get());
    }
    private static IClientFluidTypeExtensions ext(String n,int tint){
        return new IClientFluidTypeExtensions(){
            public ResourceLocation getStillTexture(){return ResourceLocation.fromNamespaceAndPath(AtomicForge.ID,"block/"+n+"_still");}
            public ResourceLocation getFlowingTexture(){return ResourceLocation.fromNamespaceAndPath(AtomicForge.ID,"block/"+n+"_flow");}
            public int getTintColor(){return tint;}
        };
    }
    private ClientSetup() {}
}
