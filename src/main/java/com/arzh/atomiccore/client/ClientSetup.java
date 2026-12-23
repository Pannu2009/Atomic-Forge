package com.arzh.atomiccore.client;
import com.arzh.atomiccore.AtomicCore;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
@EventBusSubscriber(modid=AtomicCore.ID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class ClientSetup {
    @SubscribeEvent public static void screens(RegisterMenuScreensEvent e){
        e.register(AtomicCore.EXAMPLE_MENU.get(),ExampleScreen::new);}
}
