package com.arzh.atomicforge.item;
import com.arzh.atomicforge.blockentity.AcceleratorControllerBlockEntity;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
/** Permanent controller upgrade, max level 3. Right-click controller. */
public class UpgradeItem extends Item {
 public enum Kind{SPEED,EFFICIENCY,COOLANT}
 private final Kind kind;
 public UpgradeItem(Kind kind,Properties p){super(p);this.kind=kind;}
 public Kind kind(){return kind;}
 @Override public InteractionResult useOn(UseOnContext c){
  if(c.getLevel().isClientSide) return InteractionResult.SUCCESS;
  if(!(c.getLevel().getBlockEntity(c.getClickedPos()) instanceof AcceleratorControllerBlockEntity ctrl)) return InteractionResult.PASS;
  int lvl=ctrl.applyUpgrade(kind);
  var player=c.getPlayer();
  if(lvl<0){if(player!=null)player.displayClientMessage(Component.translatable("message.atomicforge.upgrade_max"),true);return InteractionResult.SUCCESS;}
  if(player==null||!player.isCreative()) c.getItemInHand().shrink(1);
  if(player!=null)player.displayClientMessage(Component.translatable("message.atomicforge.upgrade_applied",kind.name(),lvl),true);
  return InteractionResult.SUCCESS;
 }
 @Override public void appendHoverText(ItemStack s,TooltipContext ctx,List<Component> lines,TooltipFlag f){
  lines.add(Component.translatable("tooltip.atomicforge.upgrade."+kind.name().toLowerCase()));
  lines.add(Component.translatable("tooltip.atomicforge.upgrade_use"));
 }
}
