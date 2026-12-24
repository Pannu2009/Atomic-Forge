package com.arzh.atomicforge.network;
import com.arzh.atomicforge.AtomicForge;
import com.arzh.atomicforge.blockentity.AcceleratorControllerBlockEntity;
import com.arzh.atomicforge.recipe.RecipeCatalog;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;
/**
 * Client -> server recipe selection. The server re-validates everything:
 * controller exists, player in range, recipe exists and is enabled.
 * {@code atomicforge:none} clears the selection.
 */
public record SelectRecipePayload(BlockPos pos, ResourceLocation recipeId)
        implements CustomPacketPayload {
    public static final Type<SelectRecipePayload> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(AtomicForge.ID, "select_recipe"));
    public static final StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf,
            SelectRecipePayload> STREAM_CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, SelectRecipePayload::pos,
        ResourceLocation.STREAM_CODEC, SelectRecipePayload::recipeId,
        SelectRecipePayload::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void handle(SelectRecipePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            if (player == null || player.level().isClientSide || !player.isAlive() || player.isSpectator()) return;
            if (player.distanceToSqr(payload.pos().getX() + 0.5,
                    payload.pos().getY() + 0.5, payload.pos().getZ() + 0.5) > 64) return;
            if (!(player.level().getBlockEntity(payload.pos())
                    instanceof AcceleratorControllerBlockEntity controller)) return;
            if (payload.recipeId().equals(RecipeCatalog.NONE)) {
                controller.setSelectedRecipe("");
                return;
            }
            // Server-authoritative: unknown/disabled recipes are refused.
            var holder=RecipeCatalog.byId(player.level(), payload.recipeId().toString());
            boolean present=false; if(holder!=null)for(int s=0;s<2;s++)if(holder.value().input().matches(controller.inventory.getStackInSlot(s)))present=true;
            if (holder != null && (present || controller.activeRecipe()!=null))
                controller.setSelectedRecipe(payload.recipeId().toString());
        });
    }
}
