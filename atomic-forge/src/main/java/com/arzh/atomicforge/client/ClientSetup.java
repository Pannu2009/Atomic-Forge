package com.arzh.atomicforge.client;
import com.arzh.atomicforge.AtomicForge;
import com.arzh.atomicforge.registry.ModRegistries;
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
    }
    @SubscribeEvent public static void renderers(
            EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(ModRegistries.CONTROLLER_BE.get(),
            HologramRenderer::new);
    }
    private ClientSetup() {}
}
