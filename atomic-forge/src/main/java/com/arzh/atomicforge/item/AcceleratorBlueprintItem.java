package com.arzh.atomicforge.item;
// Phase 7 snippet - NOT compiled. Copy into src/main/java/com/arzh/atomicforge/item/
import com.arzh.atomicforge.block.AcceleratorControllerBlock;
import com.arzh.atomicforge.client.BlueprintPreviewState;
import com.arzh.atomicforge.registry.ModRegistries;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Accelerator Blueprint: projects a hologram preview of one ring size
 * (7 / 11 / 16, stored in the BLUEPRINT_SIZE data component).
 *  - Sneak + right-click (air or block): cycle size.
 *  - Right-click a controller: anchor preview to it, use its facing.
 *  - Right-click ground: floor sits on the clicked block, ring extends
 *    away from the player (controller front faces the player).
 *  - Right-click the same anchor again: preview off.
 * Preview state is client-only (BlueprintPreviewState); the server only
 * persists the chosen size on the stack. No Patchouli dependency.
 */
public class AcceleratorBlueprintItem extends Item {
    public AcceleratorBlueprintItem(Properties props) { super(props); }

    public static int sizeOf(ItemStack stack) {
        Integer n = stack.get(ModRegistries.BLUEPRINT_SIZE.get());
        return n != null && (n == 7 || n == 11 || n == 16) ? n : 7;
    }
    private static int nextSize(int n) {
        return switch (n) { case 7 -> 11; case 11 -> 16; default -> 7; };
    }
    private InteractionResult cycle(Player player, ItemStack stack) {
        int n = nextSize(sizeOf(stack));
        if (!player.level().isClientSide)
            stack.set(ModRegistries.BLUEPRINT_SIZE.get(), n);
        else
            player.displayClientMessage(Component.translatable(
                "message.atomicforge.blueprint_size", n, n), true);
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }

    @Override public InteractionResultHolder<ItemStack> use(
            Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            cycle(player, stack);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        return InteractionResultHolder.pass(stack);
    }

    @Override public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        if (player == null) return InteractionResult.PASS;
        ItemStack stack = ctx.getItemInHand();
        if (player.isShiftKeyDown()) return cycle(player, stack);
        if (!ctx.getLevel().isClientSide)
            return InteractionResult.SUCCESS; // server: nothing to do
        BlockPos clicked = ctx.getClickedPos();
        BlockState st = ctx.getLevel().getBlockState(clicked);
        BlockPos anchor; Direction facing;
        if (st.getBlock() instanceof AcceleratorControllerBlock) {
            anchor = clicked; // controller cell itself (layout y=1)
            facing = st.getValue(HorizontalDirectionalBlock.FACING);
        } else {
            // Floor (y=0) on top of clicked block => controller cell y+2.
            anchor = clicked.above(2);
            facing = player.getDirection().getOpposite();
        }
        boolean on = BlueprintPreviewState.toggle(
            ctx.getLevel().dimension(), sizeOf(stack), anchor, facing);
        player.displayClientMessage(Component.translatable(on
            ? "message.atomicforge.blueprint_on"
            : "message.atomicforge.blueprint_off",
            sizeOf(stack), sizeOf(stack)), true);
        return InteractionResult.SUCCESS;
    }

    @Override public void appendHoverText(ItemStack stack,
            TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        int n = sizeOf(stack);
        lines.add(Component.translatable(
            "tooltip.atomicforge.blueprint_size", n, n)
            .withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.atomicforge.blueprint_hint")
            .withStyle(ChatFormatting.GRAY));
    }
}
