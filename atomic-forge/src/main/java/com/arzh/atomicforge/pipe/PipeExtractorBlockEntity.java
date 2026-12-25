package com.arzh.atomicforge.pipe;

import com.arzh.atomicforge.pipe.PipeLogic.Distribution;
import com.arzh.atomicforge.pipe.PipeLogic.Redstone;
import com.arzh.atomicforge.pipe.PipeLogic.Resource;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** Exists only on pipes with an extracting face. All transfers run on the server. */
public class PipeExtractorBlockEntity extends BlockEntity {
    static final class Side {
        PipeTier tier = PipeTier.NONE;
        Redstone redstone = Redstone.IGNORE;
        Distribution distribution = Distribution.ROUND_ROBIN;
        private final int[] turn = new int[Resource.values().length];
    }

    private final Map<Direction, Side> sides = new EnumMap<>(Direction.class);
    private final Map<Resource, List<PipeNetwork.Target>> cache = new EnumMap<>(Resource.class);
    private long cachedVersion = -1, cachedTime;
    private final Random random = new Random();

    public PipeExtractorBlockEntity(BlockPos pos, BlockState state) {
        super(PipeRegistry.EXTRACTOR_BE.get(), pos, state);
    }

    Side side(Direction d) { return sides.computeIfAbsent(d, k -> new Side()); }

    /** Give the installed upgrade back to the player (or drop it). */
    void eject(Direction d, Player player) {
        Side side = side(d);
        ItemStack stack = PipeRegistry.upgradeStack(side.tier);
        side.tier = PipeTier.NONE;
        setChanged();
        if (!stack.isEmpty() && !player.getAbilities().instabuild && !player.addItem(stack))
            player.drop(stack, false);
    }

    void dropUpgrades() {
        if (level == null || level.isClientSide) return;
        for (Side side : sides.values()) {
            ItemStack stack = PipeRegistry.upgradeStack(side.tier);
            if (!stack.isEmpty()) Block.popResource(level, worldPosition, stack);
            side.tier = PipeTier.NONE;
        }
    }

    void tick(Level level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof PipeBlock pipe)) return;
        long now = level.getGameTime();
        boolean powered = level.hasNeighborSignal(pos);
        for (Direction d : Direction.values()) {
            if (state.getValue(PipeBlock.SIDES.get(d)) != PipeSide.EXTRACT) continue;
            Side side = side(d);
            // Settings stay stored, but only apply while the upgrade allows them.
            if (side.tier.redstoneControl() && !side.redstone.allows(powered)) continue;
            BlockPos from = pos.relative(d);
            if (!level.isLoaded(from) || level.getBlockState(from).getBlock() instanceof PipeBlock)
                continue;
            var rates = PipeConfig.rates(side.tier);
            if (pipe.kind.carries(Resource.ENERGY))
                moveEnergy(level, from, d.getOpposite(), side, rates.energy().get());
            // Spread the work of many pipes over different ticks.
            if ((now + Math.floorMod(pos.hashCode(), 20)) % rates.interval().get() != 0) continue;
            if (pipe.kind.carries(Resource.ITEM))
                moveItems(level, from, d.getOpposite(), side, rates.items().get());
            if (pipe.kind.carries(Resource.FLUID))
                moveFluid(level, from, d.getOpposite(), side, rates.fluid().get());
        }
    }

    private List<PipeNetwork.Target> targets(Level level, BlockPos source,
            Side side, Resource resource) {
        long now = level.getGameTime();
        // The age limit also picks up chunks that have loaded since.
        if (cachedVersion != PipeNetwork.version() || now - cachedTime > 100) {
            cache.clear();
            cachedVersion = PipeNetwork.version();
            cachedTime = now;
        }
        var found = cache.computeIfAbsent(resource,
            r -> PipeNetwork.find(level, worldPosition, r));
        List<PipeNetwork.Target> usable = new ArrayList<>(found.size());
        for (var t : found)
            if (!t.pos().equals(source) && level.isLoaded(t.pos())) usable.add(t);
        Distribution mode = side.tier.distributionControl()
            ? side.distribution : Distribution.ROUND_ROBIN;
        return PipeLogic.order(usable, PipeNetwork.Target::distance, mode,
            side.turn[resource.ordinal()], random);
    }

    private void moveItems(Level level, BlockPos from, Direction face, Side side, int budget) {
        IItemHandler source = level.getCapability(Capabilities.ItemHandler.BLOCK, from, face);
        if (source == null) return;
        List<PipeNetwork.Target> targets = null;
        for (int slot = 0; slot < source.getSlots() && budget > 0; slot++) {
            if (source.extractItem(slot, budget, true).isEmpty()) continue;
            if (targets == null) targets = targets(level, from, side, Resource.ITEM);
            for (var t : targets) {
                IItemHandler out = level.getCapability(
                    Capabilities.ItemHandler.BLOCK, t.pos(), t.face());
                if (out == null) continue;
                ItemStack offer = source.extractItem(slot, budget, true);
                if (offer.isEmpty()) break;
                int fits = offer.getCount()
                    - ItemHandlerHelper.insertItemStacked(out, offer, true).getCount();
                if (fits <= 0) continue;
                ItemStack taken = source.extractItem(slot, fits, false);
                int count = taken.getCount();
                ItemStack rest = ItemHandlerHelper.insertItemStacked(out, taken, false);
                if (!rest.isEmpty()) {
                    // Destination changed its mind: put it back, never delete it.
                    ItemStack back = ItemHandlerHelper.insertItemStacked(source, rest, false);
                    if (!back.isEmpty()) Block.popResource(level, worldPosition, back);
                }
                budget -= count - rest.getCount();
                if (count > rest.getCount()) side.turn[Resource.ITEM.ordinal()]++;
                if (budget <= 0) break;
            }
        }
    }

    private void moveFluid(Level level, BlockPos from, Direction face, Side side, int budget) {
        IFluidHandler source = level.getCapability(Capabilities.FluidHandler.BLOCK, from, face);
        if (source == null || source.drain(budget, IFluidHandler.FluidAction.SIMULATE).isEmpty())
            return;
        for (var t : targets(level, from, side, Resource.FLUID)) {
            IFluidHandler out = level.getCapability(
                Capabilities.FluidHandler.BLOCK, t.pos(), t.face());
            if (out == null) continue;
            int moved = FluidUtil.tryFluidTransfer(out, source, budget, true).getAmount();
            if (moved > 0) {
                side.turn[Resource.FLUID.ordinal()]++;
                budget -= moved;
                if (budget <= 0) break;
            }
        }
    }

    private void moveEnergy(Level level, BlockPos from, Direction face, Side side, int budget) {
        IEnergyStorage source = level.getCapability(Capabilities.EnergyStorage.BLOCK, from, face);
        if (source == null || source.extractEnergy(budget, true) <= 0) return;
        for (var t : targets(level, from, side, Resource.ENERGY)) {
            IEnergyStorage out = level.getCapability(
                Capabilities.EnergyStorage.BLOCK, t.pos(), t.face());
            if (out == null || !out.canReceive()) continue;
            int offer = source.extractEnergy(budget, true);
            if (offer <= 0) break;
            int fits = out.receiveEnergy(offer, true);
            if (fits <= 0) continue;
            int taken = source.extractEnergy(fits, false);
            int accepted = out.receiveEnergy(taken, false);
            if (accepted < taken) source.receiveEnergy(taken - accepted, false);
            if (accepted > 0) {
                side.turn[Resource.ENERGY.ordinal()]++;
                budget -= accepted;
                if (budget <= 0) break;
            }
        }
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider p) {
        super.saveAdditional(tag, p);
        sides.forEach((d, side) -> {
            CompoundTag t = new CompoundTag();
            t.putString("tier", side.tier.name());
            t.putString("redstone", side.redstone.name());
            t.putString("distribution", side.distribution.name());
            tag.put(d.getName(), t);
        });
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider p) {
        super.loadAdditional(tag, p);
        sides.clear();
        for (Direction d : Direction.values()) {
            if (!tag.contains(d.getName())) continue;
            CompoundTag t = tag.getCompound(d.getName());
            Side side = side(d);
            side.tier = read(PipeTier.class, t.getString("tier"), PipeTier.NONE);
            side.redstone = read(Redstone.class, t.getString("redstone"), Redstone.IGNORE);
            side.distribution = read(Distribution.class, t.getString("distribution"),
                Distribution.ROUND_ROBIN);
        }
    }

    private static <E extends Enum<E>> E read(Class<E> type, String name, E fallback) {
        for (E e : type.getEnumConstants()) if (e.name().equals(name)) return e;
        return fallback;
    }
}
