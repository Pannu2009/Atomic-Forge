package com.arzh.atomicforge.pipe;

import com.arzh.atomicforge.pipe.PipeLogic.Distribution;
import com.arzh.atomicforge.pipe.PipeLogic.Redstone;
import com.arzh.atomicforge.pipe.PipeLogic.Resource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

/**
 * Settings and transfers for one pipe. Created when a face first
 * extracts; kept afterwards while it holds anything worth keeping
 * (upgrade, non-default settings, filter, held resources), so
 * removing the last extracting face no longer forgets them or traps
 * an upgrade. All transfers run on the server.
 *
 * Transfers are transactional against simulate/execute mismatch: a
 * destination that accepts less in execute than it promised in
 * simulate, or a source that hands over something different from
 * its simulation, never deletes resources. The remainder is first
 * offered back to the source; whatever the source will not take
 * back is held in a persisted per-side pending buffer and retried
 * before any new extraction of that resource (backpressure: while
 * something is held, that resource is not extracted again).
 */
public class PipeExtractorBlockEntity extends BlockEntity implements MenuProvider {
    public static final int FILTER_SLOTS = 9;

    static final class Side {
        PipeTier tier = PipeTier.NONE;
        Redstone redstone = Redstone.IGNORE;
        Distribution distribution = Distribution.ROUND_ROBIN;
        boolean itemWhitelist = true;
        boolean fluidWhitelist = true;
        final String[] itemFilter = new String[FILTER_SLOTS];
        final String[] fluidFilter = new String[FILTER_SLOTS];
        ItemStack pendingItem = ItemStack.EMPTY;
        FluidStack pendingFluid = FluidStack.EMPTY;
        int pendingEnergy;
        /** Last destination actually served, per resource (round-robin). */
        final String[] lastServed = new String[Resource.values().length];

        Side() {
            Arrays.fill(itemFilter, "");
            Arrays.fill(fluidFilter, "");
        }

        /**
         * Install a tier. Settings the new tier does not support are
         * reset here, at the moment of downgrade, instead of being
         * silently ignored while stored (which ran the pipe
         * fail-open) and resurrecting on a later upgrade.
         * Returns true when something was reset.
         */
        boolean setTier(PipeTier next) {
            tier = next;
            boolean reset = false;
            if (!next.redstoneControl() && redstone != Redstone.IGNORE) {
                redstone = Redstone.IGNORE;
                reset = true;
            }
            if (!next.distributionControl()
                    && distribution != Distribution.ROUND_ROBIN) {
                distribution = Distribution.ROUND_ROBIN;
                reset = true;
            }
            return reset;
        }

        boolean isDefault() {
            if (tier != PipeTier.NONE || redstone != Redstone.IGNORE
                    || distribution != Distribution.ROUND_ROBIN
                    || !itemWhitelist || !fluidWhitelist
                    || !pendingItem.isEmpty() || !pendingFluid.isEmpty()
                    || pendingEnergy != 0) return false;
            for (String s : itemFilter) if (!s.isEmpty()) return false;
            for (String s : fluidFilter) if (!s.isEmpty()) return false;
            return true;
        }
    }

    /** Immutable snapshot for the client screen. */
    public record SideView(PipeTier tier, Redstone redstone,
            Distribution distribution, boolean itemWhitelist,
            boolean fluidWhitelist, List<String> itemFilter,
            List<String> fluidFilter, String pendingItem, int pendingItemCount,
            String pendingFluid, int pendingFluidAmount, int pendingEnergy) {}

    private record Cached(PipeNetwork.Search search, long seq, long time) {}

    private final Map<Direction, Side> sides = new EnumMap<>(Direction.class);
    private final Map<Resource, Cached> cache = new EnumMap<>(Resource.class);
    private final Random random = new Random();
    private Direction openingSide = Direction.NORTH;

    public PipeExtractorBlockEntity(BlockPos pos, BlockState state) {
        super(PipeRegistry.EXTRACTOR_BE.get(), pos, state);
    }

    Side side(Direction d) { return sides.computeIfAbsent(d, k -> new Side()); }

    public SideView view(Direction d) {
        Side s = sides.getOrDefault(d, new Side());
        return new SideView(s.tier, s.redstone, s.distribution,
            s.itemWhitelist, s.fluidWhitelist,
            List.of(s.itemFilter), List.of(s.fluidFilter),
            s.pendingItem.isEmpty() ? "" : itemId(s.pendingItem),
            s.pendingItem.getCount(),
            s.pendingFluid.isEmpty() ? "" : fluidId(s.pendingFluid),
            s.pendingFluid.getAmount(), s.pendingEnergy);
    }

    /** Nothing worth keeping: the block entity may be removed. */
    boolean isEmpty() {
        for (Side s : sides.values()) if (!s.isDefault()) return false;
        return true;
    }

    void sync() {
        setChanged();
        if (level != null && !level.isClientSide)
            level.sendBlockUpdated(worldPosition, getBlockState(),
                getBlockState(), Block.UPDATE_ALL);
    }

    /** Give the installed upgrade back and reset unsupported settings. */
    boolean eject(Direction d, Player player) {
        Side side = side(d);
        ItemStack stack = PipeRegistry.upgradeStack(side.tier);
        boolean reset = side.setTier(PipeTier.NONE);
        give(player, stack);
        sync();
        return reset;
    }

    /** Give the installed upgrade back without touching settings (swap). */
    void takeUpgrade(Direction d, Player player) {
        give(player, PipeRegistry.upgradeStack(side(d).tier));
    }

    private static void give(Player player, ItemStack stack) {
        if (!stack.isEmpty() && !player.getAbilities().instabuild
                && !player.addItem(stack))
            player.drop(stack, false);
    }

    /** Pipe broken: upgrades and held items drop. Held fluid/energy
     *  have nowhere to go and are lost with the pipe. */
    void dropContents() {
        if (level == null || level.isClientSide) return;
        for (Side side : sides.values()) {
            ItemStack stack = PipeRegistry.upgradeStack(side.tier);
            if (!stack.isEmpty()) Block.popResource(level, worldPosition, stack);
            if (!side.pendingItem.isEmpty())
                Block.popResource(level, worldPosition, side.pendingItem);
            side.tier = PipeTier.NONE;
            side.pendingItem = ItemStack.EMPTY;
            side.pendingFluid = FluidStack.EMPTY;
            side.pendingEnergy = 0;
        }
    }

    // ---- GUI ----

    public void openGui(Player player, Direction side) {
        openingSide = side;
        if (player instanceof ServerPlayer sp)
            sp.openMenu(this, buf -> {
                buf.writeBlockPos(worldPosition);
                buf.writeVarInt(side.ordinal());
            });
    }

    @Override public Component getDisplayName() {
        return Component.translatable("gui.atomicforge.pipe");
    }

    @Nullable @Override public AbstractContainerMenu createMenu(
            int id, Inventory inv, Player player) {
        return new PipeMenu(id, inv, this, openingSide);
    }

    /**
     * One GUI action, already checked by the payload handler for
     * range, loaded chunk, extracting face and an open pipe menu.
     * Tier and kind gates are re-checked here, server-side.
     */
    boolean applyAction(Player player, Direction d,
            PipeActionPayload.Action action, int index, String value) {
        if (!(getBlockState().getBlock() instanceof PipeBlock pipe)) return false;
        Side side = side(d);
        switch (action) {
            case CYCLE_REDSTONE -> {
                // A stored non-default mode may always be cycled back
                // to IGNORE, so it can never trap the pipe.
                if (!side.tier.redstoneControl()
                        && side.redstone == Redstone.IGNORE) return false;
                var modes = Redstone.values();
                side.redstone = modes[(side.redstone.ordinal() + 1) % modes.length];
            }
            case CYCLE_DISTRIBUTION -> {
                if (!side.tier.distributionControl()
                        && side.distribution == Distribution.ROUND_ROBIN)
                    return false;
                var modes = Distribution.values();
                side.distribution =
                    modes[(side.distribution.ordinal() + 1) % modes.length];
            }
            case TOGGLE_ITEM_MODE -> {
                if (!pipe.kind.carries(Resource.ITEM)) return false;
                side.itemWhitelist = !side.itemWhitelist;
            }
            case TOGGLE_FLUID_MODE -> {
                if (!pipe.kind.carries(Resource.FLUID)) return false;
                side.fluidWhitelist = !side.fluidWhitelist;
            }
            case SET_ITEM_FILTER -> {
                if (!pipe.kind.carries(Resource.ITEM)
                        || index < 0 || index >= FILTER_SLOTS) return false;
                if (!value.isEmpty()) {
                    // The claimed item must be the one on the cursor.
                    ItemStack carried = player.containerMenu.getCarried();
                    if (carried.isEmpty() || !itemId(carried).equals(value)
                            || ResourceLocation.tryParse(value) == null
                            || !BuiltInRegistries.ITEM.containsKey(
                                ResourceLocation.parse(value))) return false;
                    for (int i = 0; i < FILTER_SLOTS; i++)
                        if (i != index && side.itemFilter[i].equals(value))
                            side.itemFilter[i] = "";
                }
                side.itemFilter[index] = value;
            }
            case SET_FLUID_FILTER -> {
                if (!pipe.kind.carries(Resource.FLUID)
                        || index < 0 || index >= FILTER_SLOTS) return false;
                if (!value.isEmpty()) {
                    ItemStack carried = player.containerMenu.getCarried();
                    if (!value.equals(carriedFluidId(carried))
                            || ResourceLocation.tryParse(value) == null
                            || !BuiltInRegistries.FLUID.containsKey(
                                ResourceLocation.parse(value))) return false;
                    for (int i = 0; i < FILTER_SLOTS; i++)
                        if (i != index && side.fluidFilter[i].equals(value))
                            side.fluidFilter[i] = "";
                }
                side.fluidFilter[index] = value;
            }
            case REMOVE_UPGRADE -> eject(d, player);
        }
        sync();
        return true;
    }

    /** Fluid id inside a carried container item, or "" when none. */
    public static String carriedFluidId(ItemStack stack) {
        if (stack.isEmpty()) return "";
        IFluidHandler handler = stack.getCapability(Capabilities.FluidHandler.ITEM);
        if (handler == null) return "";
        FluidStack fluid = handler.drain(Integer.MAX_VALUE,
            IFluidHandler.FluidAction.SIMULATE);
        return fluid.isEmpty() ? "" : fluidId(fluid);
    }

    public static String itemId(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    public static String fluidId(FluidStack stack) {
        return BuiltInRegistries.FLUID.getKey(stack.getFluid()).toString();
    }

    // ---- ticking ----

    void tick(Level level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof PipeBlock pipe)) return;
        long now = level.getGameTime();
        boolean powered = level.hasNeighborSignal(pos);
        for (Direction d : Direction.values()) {
            if (state.getValue(PipeBlock.SIDES.get(d)) != PipeSide.EXTRACT) continue;
            Side side = side(d);
            // The stored mode always applies (fail-closed). Downgrading
            // resets it in setTier, so this never silently runs open.
            if (!side.redstone.allows(powered)) continue;
            BlockPos from = pos.relative(d);
            if (!level.isLoaded(from)
                    || level.getBlockState(from).getBlock() instanceof PipeBlock)
                continue;
            var rates = PipeConfig.rates(side.tier);
            if (pipe.kind.carries(Resource.ENERGY))
                moveEnergy(level, from, d.getOpposite(), side, rates.energy().get());
            // Spread the work of many pipes over different ticks.
            if ((now + Math.floorMod(pos.hashCode(), 20)) % rates.interval().get() != 0)
                continue;
            if (pipe.kind.carries(Resource.ITEM))
                moveItems(level, from, d.getOpposite(), side, rates.items().get());
            if (pipe.kind.carries(Resource.FLUID))
                moveFluid(level, from, d.getOpposite(), side, rates.fluid().get());
        }
    }

    private List<PipeNetwork.Target> targets(Level level, BlockPos source,
            Side side, Resource resource) {
        long now = level.getGameTime();
        Cached cached = cache.get(resource);
        // Scoped invalidation: only a change at/next to this network's
        // footprint rebuilds it. Chunk unload/load records no block
        // change, so the cached route is re-checked against live
        // chunk state: a route segment that unloaded (or a frontier
        // chunk that loaded) rebuilds instead of transferring
        // through an unloaded pipe. The age limit stays as a
        // backstop for capability-only changes.
        if (cached == null || now - cached.time() > 100 || now < cached.time()
                || PipeNetwork.stale(level, cached.search(), cached.seq())
                || PipeNetwork.chunkStateChanged(level, cached.search())) {
            cached = new Cached(PipeNetwork.find(level, worldPosition, resource),
                PipeNetwork.seq(), now);
            cache.put(resource, cached);
        } else if (cached.seq() != PipeNetwork.seq()) {
            // Changes elsewhere do not touch this network; advance the
            // marker so they are not rescanned on every move.
            cached = new Cached(cached.search(), PipeNetwork.seq(), cached.time());
            cache.put(resource, cached);
        }
        List<PipeNetwork.Target> usable = new ArrayList<>();
        for (var t : cached.search().targets())
            if (!t.pos().equals(source) && level.isLoaded(t.pos())) usable.add(t);
        return PipeLogic.orderAfter(usable, PipeNetwork.Target::distance,
            PipeNetwork.Target::key, side.distribution,
            side.lastServed[resource.ordinal()], random);
    }

    /** Note a served destination and send it to the back of the queue. */
    private void served(List<PipeNetwork.Target> working,
            PipeNetwork.Target target, Side side, Resource resource) {
        side.lastServed[resource.ordinal()] = target.key();
        setChanged();
        working.remove(target);
        working.add(target);
    }

    // ---- items ----

    private void moveItems(Level level, BlockPos from, Direction face,
            Side side, int budget) {
        IItemHandler source = level.getCapability(
            Capabilities.ItemHandler.BLOCK, from, face);
        List<PipeNetwork.Target> working = null;
        if (!side.pendingItem.isEmpty()) {
            ItemStack before = side.pendingItem;
            if (PipeLogic.filterAllows(Arrays.asList(side.itemFilter),
                    side.itemWhitelist, itemId(side.pendingItem))) {
                working = new ArrayList<>(targets(level, from, side, Resource.ITEM));
                side.pendingItem = deliverItem(level, side.pendingItem,
                    working, side, budget);
            }
            if (!side.pendingItem.isEmpty() && source != null)
                side.pendingItem = ItemHandlerHelper.insertItemStacked(
                    source, side.pendingItem, false);
            if (side.pendingItem != before) sync();
            if (!side.pendingItem.isEmpty()) return;
        }
        if (source == null) return;
        for (int slot = 0; slot < source.getSlots() && budget > 0; slot++) {
            ItemStack offer = source.extractItem(slot, budget, true);
            if (offer.isEmpty() || !PipeLogic.filterAllows(
                    Arrays.asList(side.itemFilter), side.itemWhitelist,
                    itemId(offer))) continue;
            if (working == null)
                working = new ArrayList<>(targets(level, from, side, Resource.ITEM));
            for (var t : new ArrayList<>(working)) {
                if (budget <= 0) break;
                IItemHandler out = level.getCapability(
                    Capabilities.ItemHandler.BLOCK, t.pos(), t.face());
                if (out == null) continue;
                offer = source.extractItem(slot, budget, true);
                if (offer.isEmpty()) break;
                if (!PipeLogic.filterAllows(Arrays.asList(side.itemFilter),
                        side.itemWhitelist, itemId(offer))) break;
                int fits = offer.getCount() - ItemHandlerHelper
                    .insertItemStacked(out, offer, true).getCount();
                if (fits <= 0) continue;
                ItemStack taken = source.extractItem(slot, fits, false);
                if (taken.isEmpty()) break;
                ItemStack rest;
                if (!PipeLogic.filterAllows(Arrays.asList(side.itemFilter),
                        side.itemWhitelist, itemId(taken))) {
                    rest = taken;
                } else {
                    rest = ItemHandlerHelper.insertItemStacked(out, taken, false);
                }
                int delivered = taken.getCount() - rest.getCount();
                if (delivered > 0) {
                    budget -= delivered;
                    served(working, t, side, Resource.ITEM);
                }
                if (!rest.isEmpty()) {
                    // Destination accepted less than simulated, or the
                    // source handed over something else: return it,
                    // hold what will not go back, stop extracting.
                    rest = ItemHandlerHelper.insertItemStacked(source, rest, false);
                    if (!rest.isEmpty()) side.pendingItem = rest;
                    sync();
                    return;
                }
            }
        }
    }

    /** Insert up to cap of stack into targets; return the remainder. */
    private ItemStack deliverItem(Level level, ItemStack stack,
            List<PipeNetwork.Target> working, Side side, int cap) {
        ItemStack rest = stack;
        for (var t : new ArrayList<>(working)) {
            if (rest.isEmpty() || cap <= 0) break;
            IItemHandler out = level.getCapability(
                Capabilities.ItemHandler.BLOCK, t.pos(), t.face());
            if (out == null) continue;
            ItemStack offer = rest.copy();
            offer.setCount(Math.min(cap, rest.getCount()));
            ItemStack left = ItemHandlerHelper.insertItemStacked(out, offer, false);
            int delivered = offer.getCount() - left.getCount();
            if (delivered <= 0) continue;
            cap -= delivered;
            ItemStack next = rest.copy();
            next.setCount(rest.getCount() - delivered);
            rest = next.getCount() <= 0 ? ItemStack.EMPTY : next;
            served(working, t, side, Resource.ITEM);
        }
        return rest;
    }

    // ---- fluid ----

    private void moveFluid(Level level, BlockPos from, Direction face,
            Side side, int budget) {
        IFluidHandler source = level.getCapability(
            Capabilities.FluidHandler.BLOCK, from, face);
        List<PipeNetwork.Target> working = null;
        if (!side.pendingFluid.isEmpty()) {
            FluidStack before = side.pendingFluid;
            if (PipeLogic.filterAllows(Arrays.asList(side.fluidFilter),
                    side.fluidWhitelist, fluidId(side.pendingFluid))) {
                working = new ArrayList<>(targets(level, from, side, Resource.FLUID));
                side.pendingFluid = deliverFluid(level, side.pendingFluid,
                    working, side, budget);
            }
            if (!side.pendingFluid.isEmpty() && source != null) {
                int back = PipeLogic.clampAccepted(
                    source.fill(side.pendingFluid.copy(),
                        IFluidHandler.FluidAction.EXECUTE),
                    side.pendingFluid.getAmount());
                side.pendingFluid = shrink(side.pendingFluid, back);
            }
            if (side.pendingFluid != before) sync();
            if (!side.pendingFluid.isEmpty()) return;
        }
        if (source == null) return;
        FluidStack sim = source.drain(budget, IFluidHandler.FluidAction.SIMULATE);
        if (sim.isEmpty() || !PipeLogic.filterAllows(
                Arrays.asList(side.fluidFilter), side.fluidWhitelist,
                fluidId(sim))) return;
        if (working == null)
            working = new ArrayList<>(targets(level, from, side, Resource.FLUID));
        for (var t : new ArrayList<>(working)) {
            if (budget <= 0) break;
            IFluidHandler out = level.getCapability(
                Capabilities.FluidHandler.BLOCK, t.pos(), t.face());
            if (out == null) continue;
            sim = source.drain(budget, IFluidHandler.FluidAction.SIMULATE);
            if (sim.isEmpty() || !PipeLogic.filterAllows(
                    Arrays.asList(side.fluidFilter), side.fluidWhitelist,
                    fluidId(sim))) break;
            int fits = PipeLogic.clampAccepted(
                out.fill(sim.copy(), IFluidHandler.FluidAction.SIMULATE),
                sim.getAmount());
            if (fits <= 0) continue;
            FluidStack want = sim.copy();
            want.setAmount(fits);
            FluidStack drained = source.drain(want,
                IFluidHandler.FluidAction.EXECUTE);
            if (drained.isEmpty()) break;
            int accepted = 0;
            if (PipeLogic.filterAllows(Arrays.asList(side.fluidFilter),
                    side.fluidWhitelist, fluidId(drained)))
                accepted = PipeLogic.clampAccepted(
                    out.fill(drained.copy(), IFluidHandler.FluidAction.EXECUTE),
                    drained.getAmount());
            if (accepted > 0) {
                budget -= accepted;
                served(working, t, side, Resource.FLUID);
            }
            FluidStack rest = shrink(drained, accepted);
            if (!rest.isEmpty()) {
                int back = PipeLogic.clampAccepted(
                    source.fill(rest.copy(), IFluidHandler.FluidAction.EXECUTE),
                    rest.getAmount());
                rest = shrink(rest, back);
                if (!rest.isEmpty()) side.pendingFluid = rest;
                sync();
                return;
            }
        }
    }

    private FluidStack deliverFluid(Level level, FluidStack stack,
            List<PipeNetwork.Target> working, Side side, int cap) {
        FluidStack rest = stack;
        for (var t : new ArrayList<>(working)) {
            if (rest.isEmpty() || cap <= 0) break;
            IFluidHandler out = level.getCapability(
                Capabilities.FluidHandler.BLOCK, t.pos(), t.face());
            if (out == null) continue;
            FluidStack offer = rest.copy();
            offer.setAmount(Math.min(cap, rest.getAmount()));
            int accepted = PipeLogic.clampAccepted(
                out.fill(offer, IFluidHandler.FluidAction.EXECUTE),
                offer.getAmount());
            if (accepted <= 0) continue;
            cap -= accepted;
            rest = shrink(rest, accepted);
            served(working, t, side, Resource.FLUID);
        }
        return rest;
    }

    private static FluidStack shrink(FluidStack stack, int by) {
        if (by <= 0) return stack;
        if (by >= stack.getAmount()) return FluidStack.EMPTY;
        FluidStack out = stack.copy();
        out.setAmount(stack.getAmount() - by);
        return out;
    }

    // ---- energy ----

    private void moveEnergy(Level level, BlockPos from, Direction face,
            Side side, int budget) {
        IEnergyStorage source = level.getCapability(
            Capabilities.EnergyStorage.BLOCK, from, face);
        List<PipeNetwork.Target> working = null;
        if (side.pendingEnergy > 0) {
            working = new ArrayList<>(targets(level, from, side, Resource.ENERGY));
            int before = side.pendingEnergy;
            side.pendingEnergy = deliverEnergy(level, side.pendingEnergy,
                working, side, budget);
            budget -= before - side.pendingEnergy;
            if (side.pendingEnergy > 0 && source != null) {
                int back = PipeLogic.clampAccepted(
                    source.receiveEnergy(side.pendingEnergy, false),
                    side.pendingEnergy);
                side.pendingEnergy -= back;
            }
            if (side.pendingEnergy != before) sync();
            if (side.pendingEnergy > 0) return;
            if (budget <= 0) return;
        }
        if (source == null || source.extractEnergy(budget, true) <= 0) return;
        if (working == null)
            working = new ArrayList<>(targets(level, from, side, Resource.ENERGY));
        for (var t : new ArrayList<>(working)) {
            if (budget <= 0) break;
            IEnergyStorage out = level.getCapability(
                Capabilities.EnergyStorage.BLOCK, t.pos(), t.face());
            if (out == null || !out.canReceive()) continue;
            int offer = source.extractEnergy(budget, true);
            if (offer <= 0) break;
            int fits = PipeLogic.clampAccepted(out.receiveEnergy(offer, true), offer);
            if (fits <= 0) continue;
            int taken = Math.max(0, source.extractEnergy(fits, false));
            if (taken <= 0) break;
            int accepted = PipeLogic.clampAccepted(
                out.receiveEnergy(taken, false), taken);
            if (accepted > 0) {
                budget -= accepted;
                served(working, t, side, Resource.ENERGY);
            }
            int rest = taken - accepted;
            if (rest > 0) {
                int back = PipeLogic.clampAccepted(
                    source.receiveEnergy(rest, false), rest);
                if (rest - back > 0) side.pendingEnergy += rest - back;
                sync();
                return;
            }
        }
    }

    private int deliverEnergy(Level level, int amount,
            List<PipeNetwork.Target> working, Side side, int cap) {
        int rest = amount;
        for (var t : new ArrayList<>(working)) {
            if (rest <= 0 || cap <= 0) break;
            IEnergyStorage out = level.getCapability(
                Capabilities.EnergyStorage.BLOCK, t.pos(), t.face());
            if (out == null || !out.canReceive()) continue;
            int accepted = PipeLogic.clampAccepted(
                out.receiveEnergy(Math.min(cap, rest), false),
                Math.min(cap, rest));
            if (accepted <= 0) continue;
            cap -= accepted;
            rest -= accepted;
            served(working, t, side, Resource.ENERGY);
        }
        return rest;
    }

    // ---- persistence + sync ----

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider p) {
        super.saveAdditional(tag, p);
        sides.forEach((d, side) -> {
            CompoundTag t = new CompoundTag();
            t.putString("tier", side.tier.name());
            t.putString("redstone", side.redstone.name());
            t.putString("distribution", side.distribution.name());
            t.putBoolean("itemWhitelist", side.itemWhitelist);
            t.putBoolean("fluidWhitelist", side.fluidWhitelist);
            for (int i = 0; i < FILTER_SLOTS; i++) {
                if (!side.itemFilter[i].isEmpty())
                    t.putString("itemFilter" + i, side.itemFilter[i]);
                if (!side.fluidFilter[i].isEmpty())
                    t.putString("fluidFilter" + i, side.fluidFilter[i]);
            }
            if (!side.pendingItem.isEmpty())
                t.put("pendingItem", side.pendingItem.saveOptional(p));
            if (!side.pendingFluid.isEmpty())
                t.put("pendingFluid", side.pendingFluid.saveOptional(p));
            if (side.pendingEnergy != 0) t.putInt("pendingEnergy", side.pendingEnergy);
            for (Resource r : Resource.values())
                if (side.lastServed[r.ordinal()] != null)
                    t.putString("lastServed" + r.ordinal(),
                        side.lastServed[r.ordinal()]);
            tag.put(d.getName(), t);
        });
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider p) {
        super.loadAdditional(tag, p);
        sides.clear();
        cache.clear();
        for (Direction d : Direction.values()) {
            if (!tag.contains(d.getName())) continue;
            CompoundTag t = tag.getCompound(d.getName());
            Side side = side(d);
            side.tier = read(PipeTier.class, t.getString("tier"), PipeTier.NONE);
            side.redstone = read(Redstone.class, t.getString("redstone"),
                Redstone.IGNORE);
            side.distribution = read(Distribution.class,
                t.getString("distribution"), Distribution.ROUND_ROBIN);
            // Migrate saves from before downgrade-reset: a stored mode
            // the tier cannot control is reset, never run fail-open.
            side.setTier(side.tier);
            if (t.contains("itemWhitelist"))
                side.itemWhitelist = t.getBoolean("itemWhitelist");
            if (t.contains("fluidWhitelist"))
                side.fluidWhitelist = t.getBoolean("fluidWhitelist");
            for (int i = 0; i < FILTER_SLOTS; i++) {
                side.itemFilter[i] = t.getString("itemFilter" + i);
                side.fluidFilter[i] = t.getString("fluidFilter" + i);
            }
            side.pendingItem = t.contains("pendingItem")
                ? ItemStack.parseOptional(p, t.getCompound("pendingItem"))
                : ItemStack.EMPTY;
            side.pendingFluid = t.contains("pendingFluid")
                ? FluidStack.parseOptional(p, t.getCompound("pendingFluid"))
                : FluidStack.EMPTY;
            side.pendingEnergy = Math.max(0, t.getInt("pendingEnergy"));
            for (Resource r : Resource.values()) {
                String key = t.getString("lastServed" + r.ordinal());
                side.lastServed[r.ordinal()] = key.isEmpty() ? null : key;
            }
        }
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider p) {
        CompoundTag t = super.getUpdateTag(p);
        saveAdditional(t, p);
        return t;
    }

    @Nullable @Override public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override public void onDataPacket(Connection net,
            ClientboundBlockEntityDataPacket pkt, HolderLookup.Provider p) {
        if (pkt.getTag() != null) loadAdditional(pkt.getTag(), p);
    }

    private static <E extends Enum<E>> E read(Class<E> type, String name, E fallback) {
        for (E e : type.getEnumConstants()) if (e.name().equals(name)) return e;
        return fallback;
    }
}
