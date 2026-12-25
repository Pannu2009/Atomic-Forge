package com.arzh.atomicforge.pipe;

import com.arzh.atomicforge.AtomicForge;
import com.arzh.atomicforge.machine.CooldownGate;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client -> server pipe GUI action. The server re-validates
 * everything: player alive and in range, chunk loaded, block entity
 * present, face actually extracting, a pipe menu open for this
 * position, and (in the block entity) tier/kind gates plus the
 * carried stack matching any claimed filter entry.
 */
public record PipeActionPayload(BlockPos pos, int side, int action,
        int index, String value) implements CustomPacketPayload {

    public enum Action {
        CYCLE_REDSTONE, CYCLE_DISTRIBUTION, TOGGLE_ITEM_MODE,
        TOGGLE_FLUID_MODE, SET_ITEM_FILTER, SET_FLUID_FILTER,
        REMOVE_UPGRADE
    }

    public static final Type<PipeActionPayload> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(AtomicForge.ID, "pipe_action"));
    public static final StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf,
            PipeActionPayload> STREAM_CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, PipeActionPayload::pos,
        ByteBufCodecs.VAR_INT, PipeActionPayload::side,
        ByteBufCodecs.VAR_INT, PipeActionPayload::action,
        ByteBufCodecs.VAR_INT, PipeActionPayload::index,
        ByteBufCodecs.STRING_UTF8, PipeActionPayload::value,
        PipeActionPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    /** At most one action attempt per 2 ticks per player, recorded
     *  even for refused attempts. */
    private static final CooldownGate<UUID> COOLDOWN = new CooldownGate<>(2);

    public static void handle(PipeActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            if (player == null || player.level().isClientSide
                    || !player.isAlive() || player.isSpectator()) return;
            if (payload.side() < 0 || payload.side() >= Direction.values().length
                    || payload.action() < 0
                    || payload.action() >= Action.values().length
                    || payload.value() == null || payload.value().length() > 128)
                return;
            if (player.distanceToSqr(payload.pos().getX() + 0.5,
                    payload.pos().getY() + 0.5, payload.pos().getZ() + 0.5) > 64)
                return;
            if (!COOLDOWN.tryAcquire(player.getUUID(),
                    player.level().getGameTime())) return;
            // Never force-load a chunk for a client-supplied position.
            if (!player.level().isLoaded(payload.pos())) return;
            if (!(player.level().getBlockEntity(payload.pos())
                    instanceof PipeExtractorBlockEntity be)) return;
            Direction side = Direction.values()[payload.side()];
            var state = player.level().getBlockState(payload.pos());
            if (!(state.getBlock() instanceof PipeBlock)
                    || state.getValue(PipeBlock.SIDES.get(side)) != PipeSide.EXTRACT)
                return;
            if (!(player.containerMenu instanceof PipeMenu menu)
                    || !menu.pos().equals(payload.pos())) return;
            be.applyAction(player, side, Action.values()[payload.action()],
                payload.index(), payload.value());
        });
    }
}
