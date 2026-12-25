package com.arzh.atomicforge.compat.jade;
import com.arzh.atomicforge.block.AcceleratorControllerBlock;
import com.arzh.atomicforge.block.SimpleMachineBlock;
import com.arzh.atomicforge.blockentity.AcceleratorControllerBlockEntity;
import com.arzh.atomicforge.blockentity.SimpleMachineBlockEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;
/** Optional Jade tooltips; only loaded when Jade is installed. */
@WailaPlugin
public class AtomicForgeJadePlugin implements IWailaPlugin {
 public static final ResourceLocation UID=ResourceLocation.fromNamespaceAndPath("atomicforge","accelerator");
 @Override public void register(IWailaCommonRegistration registration) {}
 @Override public void registerClient(IWailaClientRegistration registration) {
  registration.registerBlockComponent(Provider.INSTANCE, AcceleratorControllerBlock.class);
  registration.registerBlockComponent(Provider.INSTANCE, SimpleMachineBlock.class);
 }
 static class Provider implements IBlockComponentProvider {
  static final Provider INSTANCE=new Provider();
  @Override public void appendTooltip(ITooltip tooltip,BlockAccessor accessor,IPluginConfig config){
   if(accessor.getBlockEntity() instanceof AcceleratorControllerBlockEntity c){
    tooltip.add(c.isFormed()?Component.translatable("jade.atomicforge.formed",c.formedSize(),c.formedSize(),c.formedHeight(),c.formedCoils()):Component.translatable("jade.atomicforge.unformed"));
    tooltip.add(Component.translatable("jade.atomicforge.status",c.detail().label));
    tooltip.add(Component.literal(String.format("Pressure: %.1f bar  Temp: %.0f C",c.state.pressure.current(),c.state.temperature.current())));
   } else if(accessor.getBlockEntity() instanceof SimpleMachineBlockEntity m){
    tooltip.add(Component.translatable("jade.atomicforge.status",m.status().label));
    tooltip.add(Component.translatable("jade.atomicforge.temp",String.format("%.0f",m.temperature.current())));
   }
  }
  @Override public ResourceLocation getUid(){return UID;}
 }
}
