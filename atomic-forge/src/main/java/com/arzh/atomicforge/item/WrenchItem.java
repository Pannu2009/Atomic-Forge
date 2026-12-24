package com.arzh.atomicforge.item;
import com.arzh.atomicforge.blockentity.AcceleratorControllerBlockEntity;
import com.arzh.atomicforge.blockentity.AcceleratorComponentBlockEntity;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
/** Wrench: rotate machines; sneak-click accelerator parts to revalidate. */
public class WrenchItem extends Item {
 public WrenchItem(Properties p){super(p);}
 @Override public InteractionResult useOn(UseOnContext c){
  var level=c.getLevel(); var pos=c.getClickedPos(); var state=level.getBlockState(pos);
  if(level.isClientSide) return InteractionResult.SUCCESS;
  var player=c.getPlayer();
  if(player!=null && player.isShiftKeyDown()){
   AcceleratorControllerBlockEntity ctrl=null;
   if(level.getBlockEntity(pos) instanceof AcceleratorControllerBlockEntity b) ctrl=b;
   else if(level.getBlockEntity(pos) instanceof AcceleratorComponentBlockEntity b) ctrl=b.linkedController();
   if(ctrl!=null){ctrl.requestRevalidate();ctrl.revalidate();
    player.displayClientMessage(Component.translatable(ctrl.isFormed()?"message.atomicforge.wrench_formed":"message.atomicforge.wrench_unformed",ctrl.formedSize()),true);
    return InteractionResult.SUCCESS;}
  }
  if(state.hasProperty(HorizontalDirectionalBlock.FACING)){
   BlockState rotated=state.setValue(HorizontalDirectionalBlock.FACING,state.getValue(HorizontalDirectionalBlock.FACING).getClockWise());
   level.setBlock(pos,rotated,3);
   if(level.getBlockEntity(pos) instanceof AcceleratorControllerBlockEntity b){b.requestRevalidate();b.revalidate();}
   return InteractionResult.SUCCESS;
  }
  return InteractionResult.PASS;
 }
 @Override public void appendHoverText(ItemStack s,TooltipContext ctx,List<Component> lines,TooltipFlag f){
  lines.add(Component.translatable("tooltip.atomicforge.wrench"));
  lines.add(Component.translatable("tooltip.atomicforge.wrench_sneak"));
 }
}
