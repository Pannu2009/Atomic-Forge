package com.arzh.atomicforge.advancement;

import com.arzh.atomicforge.AtomicForge;
import java.util.UUID;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * Server-side advancement granting for Atomic Forge.
 *
 * <p>Every advancement in {@code data/atomicforge/advancement/} uses a
 * single {@code minecraft:impossible} criterion named {@value #CRITERION}:
 * it can never fire on its own, so the only way to earn one is a call into
 * this class from a server code path (controller formed, recipe complete,
 * boiler/controller steam). There is deliberately no client entry point —
 * every method here takes a {@link ServerPlayer} or {@link ServerLevel},
 * which do not exist on the client, so a modified client cannot grant
 * itself anything.
 *
 * <p>Attribution: a multiblock has no single "owner" in the tick code, so
 * events credit (a) every player within {@link #NEARBY_RADIUS} blocks of
 * the machine — the builder standing next to the ring they just closed —
 * and (b) the controller's recorded operator (last player to open its GUI,
 * or the nearest player when it first formed), so an automated recipe
 * finishing while its owner is elsewhere still counts for them. Awarding
 * an already-earned criterion is a no-op in vanilla, so repeat calls from
 * periodic checks are safe.
 */
public final class AtomicForgeAdvancements {
    /** Criterion name shared by every advancement JSON in this mod. */
    public static final String CRITERION = "trigger";
    /** How close a player must be to a machine to be credited for it. */
    public static final double NEARBY_RADIUS = 32.0;

    public static final ResourceLocation FORM_7X7 = id("form_7x7");
    public static final ResourceLocation FIRST_TRANSMUTATION =
        id("first_transmutation");
    public static final ResourceLocation STEAM_AGE = id("steam_age");
    public static final ResourceLocation FORM_11X11 = id("form_11x11");
    public static final ResourceLocation FORM_16X16 = id("form_16x16");
    public static final ResourceLocation HEART_OF_THE_SEA =
        id("heart_of_the_sea");

    /** Output item id that earns {@link #HEART_OF_THE_SEA}. */
    public static final String HEART_OF_THE_SEA_ITEM =
        "minecraft:heart_of_the_sea";

    private AtomicForgeAdvancements() {}

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(AtomicForge.ID, path);
    }

    /** Advancement for a formed ring of the given size, or null. */
    @Nullable
    public static ResourceLocation forFormedSize(int formedSize) {
        return switch (formedSize) {
            case 7 -> FORM_7X7;
            case 11 -> FORM_11X11;
            case 16 -> FORM_16X16;
            default -> null;
        };
    }

    /** Free-size milestones (IDs kept from fixed tiers): every
     *  satisfied milestone, so building big first grants the chain. */
    public static java.util.List<ResourceLocation> forFormed(int width, int coils) {
        java.util.List<ResourceLocation> out = new java.util.ArrayList<>();
        if (width >= 7 && coils >= 14) out.add(FORM_7X7);
        if (width >= 11 && coils >= 48) out.add(FORM_11X11);
        if (width >= 16 && coils >= 80) out.add(FORM_16X16);
        return out;
    }

    /** Grant one advancement to one player. Server thread only. */
    public static boolean grant(ServerPlayer player, ResourceLocation id) {
        if (player == null || id == null || player.getServer() == null)
            return false;
        AdvancementHolder holder =
            player.getServer().getAdvancements().get(id);
        // Null when a datapack removed the advancement: skip, never crash.
        if (holder == null) return false;
        return player.getAdvancements().award(holder, CRITERION);
    }

    /**
     * Grant to every player within {@link #NEARBY_RADIUS} of {@code pos},
     * plus the recorded operator if they are online anywhere.
     *
     * @return the nearest player in radius (whether or not they still
     *         needed the advancement), so a controller with no operator
     *         yet can adopt its builder; null if nobody is in radius
     */
    @Nullable
    public static ServerPlayer grantNearbyAndOperator(ServerLevel level,
            BlockPos pos, ResourceLocation id, @Nullable UUID operator) {
        ServerPlayer nearest = grantNearby(level, pos, id);
        if (operator != null) {
            ServerPlayer op =
                level.getServer().getPlayerList().getPlayer(operator);
            if (op != null && op != nearest) grant(op, id);
        }
        return nearest;
    }

    /**
     * Grant to every player within {@link #NEARBY_RADIUS} of {@code pos}.
     *
     * @return the nearest player in radius, or null if there is none
     */
    @Nullable
    public static ServerPlayer grantNearby(ServerLevel level, BlockPos pos,
            ResourceLocation id) {
        double radiusSqr = NEARBY_RADIUS * NEARBY_RADIUS;
        double cx = pos.getX() + 0.5, cy = pos.getY() + 0.5,
            cz = pos.getZ() + 0.5;
        ServerPlayer nearest = null;
        double nearestSqr = Double.MAX_VALUE;
        for (ServerPlayer player : level.players()) {
            double distSqr = player.distanceToSqr(cx, cy, cz);
            if (distSqr > radiusSqr) continue;
            grant(player, id);
            if (distSqr < nearestSqr) {
                nearestSqr = distSqr;
                nearest = player;
            }
        }
        return nearest;
    }
}
