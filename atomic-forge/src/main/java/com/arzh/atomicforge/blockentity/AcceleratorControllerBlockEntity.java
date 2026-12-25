package com.arzh.atomicforge.blockentity;
import com.arzh.atomicforge.block.AcceleratorComponentBlock;
import com.arzh.atomicforge.block.AcceleratorControllerBlock;
import com.arzh.atomicforge.menu.AcceleratorMenu;
import com.arzh.atomicforge.multiblock.AcceleratorLayout;
import com.arzh.atomicforge.multiblock.AcceleratorMultiblock;
import com.arzh.atomicforge.multiblock.AcceleratorSize;
import com.arzh.atomicforge.multiblock.ComponentKind;
import com.arzh.atomicforge.multiblock.FreeSizeLogic;
import com.arzh.atomicforge.machine.GuiEncoding;
import com.arzh.atomicforge.machine.Membership;
import com.arzh.atomicforge.machine.PortCounter;
import com.arzh.atomicforge.machine.ProcessingLogic;
import com.arzh.atomicforge.machine.CoolingLogic;
import com.arzh.atomicforge.machine.DirtyThrottle;
import com.arzh.atomicforge.machine.StructureBounds;
import com.arzh.atomicforge.machine.FormedParticles;
import com.arzh.atomicforge.AtomicForgeConfig;
import com.arzh.atomicforge.advancement.AtomicForgeAdvancements;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import com.arzh.atomicforge.fluid.ThermalFluids;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import com.arzh.atomicforge.recipe.RecipeCatalog;
import com.arzh.atomicforge.recipe.TransmutationRecipe;
import com.arzh.atomicforge.registry.ModRegistries;
import com.arzh.atomiccore.api.MachineStatus;
import com.arzh.atomiccore.machine.AbstractMachineBlockEntity;
import com.arzh.atomiccore.machine.MachineState;
import com.arzh.atomiccore.multiblock.MultiblockDefinition;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import java.util.UUID;
import net.minecraft.world.item.Item;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
/**
 * Authoritative accelerator controller on Atomic Core shared state.
 * Validates 7x7 / 11x11 / 16x16 rings in all four rotations, explicitly
 * links every component at formation, refuses components claimed by
 * another formed controller, and keeps its formed state across chunk
 * unloads (unloaded cells never invalidate the structure).
 */
public class AcceleratorControllerBlockEntity extends AbstractMachineBlockEntity
        implements MenuProvider {
    private int formedSize = 0; // formed width (legacy name)
    private int formedHeight = 0;
    private int formedCoils = 0;
    private int controllerLeft = 0;
    private int controllerDown = 0;
    private FreeSizeLogic.Stage validationStage = FreeSizeLogic.Stage.INVALID;
    private int validationPercent = 0;
    private int missingCoils = 0;
    private boolean validating = false;
    private int matched = 0, total = 0;
    private final Map<ComponentKind, Integer> portCounts = new EnumMap<>(ComponentKind.class);
    private boolean revalidateRequested = true;
    private List<BlockPos> linkedCells = List.of();
    private int lastExtraHash = Integer.MIN_VALUE;
    private int lastImportantHash = Integer.MIN_VALUE;
    private long lastPacketTick = -100;
    private boolean contentsDropped = false;
    /** Loaded controllers, for glass/interior change notification:
     *  those blocks hold no link, so a break/place inside a possible
     *  structure footprint asks every nearby controller to revalidate
     *  (weak keys: unloaded/broken controllers fall out on their own). */
    private static final Set<AcceleratorControllerBlockEntity> LOADED =
        Collections.newSetFromMap(new WeakHashMap<>());
    /** setChanged coalescing: continuous state (progress, tanks,
     *  transfers) marks the chunk dirty at most every
     *  DirtyThrottle.INTERVAL_TICKS; discrete changes flush at once. */
    private final DirtyThrottle dirtyThrottle = new DirtyThrottle();
    // Advancement attribution: last player to open this controller's GUI
    // (or the nearest player when it first formed). Persisted so a recipe
    // finishing under automation still credits its operator. Server only.
    private UUID operatorUuid = null;
    // Processing (Phase 5, data-driven). Inputs are consumed once at
    // start; activeRecipeId + consumed snapshot + elapsed persist in NBT
    // so pause/unload/reload can neither lose inputs nor duplicate outputs.
    // selectedRecipeId is the player's explicit target (GUI/JEI), persisted
    // across saves; a recipe removed by datapack reload clears safely.
    private String activeRecipeId = "";
    private String selectedRecipeId = "";
    private String activeConsumed = ""; // "itemId=count;..." snapshot
    private String activeFluidId = "";
    private int activeFluidAmount = 0;
    // Consumed fluid owed back after a datapack reload removed the
    // active recipe but the destination tank could not take it all
    // (full, or holding another fluid). "fluidId=amount;..." like
    // activeConsumed; persisted in NBT and retried every server tick
    // until each entry fits, so the refund is never silently deleted.
    private String pendingFluidRefunds = "";
    private int progressTicks = 0;
    private ProcessingLogic.Detail detail = ProcessingLogic.Detail.INVALID;
    private final int[] guiCache = new int[GuiEncoding.COUNT];
    public final FluidTank coolantTank = new FluidTank(64_000,
        f -> f.getFluid() == ThermalFluids.COLD.get() || f.getFluid() == ThermalFluids.ICE.get()) {
        @Override protected void onContentsChanged() { markDirty(); } };
    /** Steam is the only pressure source: 100 mB steam = 1 bar. */
    public static final int STEAM_MB_PER_BAR = ProcessingLogic.STEAM_MB_PER_BAR;
    public final FluidTank steamTank = new FluidTank(64_000,
        f -> f.getFluid() == ThermalFluids.STEAM.get()) {
        @Override protected void onContentsChanged() { markDirty(); } };
    // Steam ledger for the active recipe (ProcessingLogic.planSteam):
    // prepaid credit minus debt, mB. Each tick's share of the fixed
    // total (pressure * 100 mB) is paid before progress advances; a
    // tank that cannot cover the share pauses the machine, so a steam
    // trickle can no longer carry a recipe to completion.
    private double steamBalanceMb = 0;
    public double steamPressureBar() { return steamTank.getFluidAmount() / (double) STEAM_MB_PER_BAR; }
    private void syncSteamPressure() {
        state.pressure.set(Math.min(250.0, steamPressureBar()));
        TransmutationRecipe sel = activeRecipe() != null ? activeRecipe() : selectedRecipe();
        state.pressure.setTarget(sel != null ? sel.requiredPressure() : 0.0);
    }
    private final FormedParticles formedParticles = new FormedParticles();
    private boolean overheatLatched = false;
    private int coolantRemainderMilli = 0;
    // 1.0.6 migration: machine upgrades were removed. Levels installed
    // in a pre-1.0.6 save are read once in loadAdditional into these
    // pending counts and refunded as their crafting materials on the
    // first server tick (or on controller break, whichever is first);
    // the pending counts persist until paid so an unload in between
    // cannot lose or duplicate the refund. Never read for processing.
    private int legacyRefundSpeed=0, legacyRefundEfficiency=0, legacyRefundCoolant=0;
    /** FE/t scaled by tier speed (recipe total not discounted). */
    public double speedMultiplier() {
        return FreeSizeLogic.speed(formedCoils, AtomicForgeConfig.FREE_BASE_COILS.get());
    }
    public int coolantRateMbPerSec() {
        return FreeSizeLogic.coolantRateMbPerSec(
            AtomicForgeConfig.FREE_COOLANT_BASE_MB_PER_SEC.get(), speedMultiplier());
    }
    private int effectiveEnergy(TransmutationRecipe r){
        return ProcessingLogic.energyPerTickAtSpeed(r.energyPerTick(), speedMultiplier());}
    /** Drop the one-time material refund for upgrades installed in a
     *  pre-1.0.6 save (per level: the upgrade recipe's ingredients -
     *  4 redstone / gold ingots / blue ice plus 1 accelerator coil).
     *  Server only; clears the pending counts before dropping and
     *  marks dirty, so it pays exactly once. */
    private void dropLegacyUpgradeRefund() {
        if (level == null || level.isClientSide) return;
        int speed=legacyRefundSpeed, eff=legacyRefundEfficiency, cool=legacyRefundCoolant;
        if (speed<=0 && eff<=0 && cool<=0) return;
        legacyRefundSpeed=legacyRefundEfficiency=legacyRefundCoolant=0;
        if (speed>0) { drop(new ItemStack(Items.REDSTONE, 4*speed)); }
        if (eff>0) { drop(new ItemStack(Items.GOLD_INGOT, 4*eff)); }
        if (cool>0) { drop(new ItemStack(Items.BLUE_ICE, 4*cool)); }
        int coils=speed+eff+cool;
        if (coils>0) drop(new ItemStack(ModRegistries.COIL_ITEM.get(), coils));
        markDirtyNow();
    }

    private boolean coolantAppliedThisTick = false;
    private boolean idleCoolingActive = false;
    private void playSound(net.minecraft.sounds.SoundEvent s,float vol,float pitch){if(level!=null&&!level.isClientSide&&AtomicForgeConfig.ENABLE_SOUNDS.get())level.playSound(null,worldPosition,s,SoundSource.BLOCKS,vol,pitch);}
    /**
     * Fluid input view, tanks [recipe input, coolant, steam]. Fill is
     * routed by fluid type: steam -> steam tank (pressure = steam,
     * 100 mB = 1 bar), cold/ice -> coolant tank, water -> recipe input
     * tank, anything else rejected (no permanent jam).
     * {@code isFluidValid} mirrors that routing exactly, so a fluid the
     * predicate accepts is one fill will actually route to that tank.
     */
    public IFluidHandler fluidInputHandler() {
        return new IFluidHandler() {
            public int getTanks(){return 3;}
            public FluidStack getFluidInTank(int t){return t==0?state.inputTank.getFluid():t==1?coolantTank.getFluid():t==2?steamTank.getFluid():FluidStack.EMPTY;}
            public int getTankCapacity(int t){return t==0?state.inputTank.getCapacity():t==1?coolantTank.getCapacity():t==2?steamTank.getCapacity():0;}
            public boolean isFluidValid(int t,FluidStack f){
                if(f==null||f.isEmpty()) return false;
                return t==0?f.getFluid()==net.minecraft.world.level.material.Fluids.WATER&&state.inputTank.isFluidValid(f)
                    :t==1?coolantTank.isFluidValid(f)
                    :t==2?steamTank.isFluidValid(f):false;}
            public int fill(FluidStack f,FluidAction a){
                if(!isTransferActive()||f==null||f.isEmpty()) return 0;
                int n = steamTank.isFluidValid(f)?steamTank.fill(f,a)
                    :coolantTank.isFluidValid(f)?coolantTank.fill(f,a)
                    :f.getFluid()==net.minecraft.world.level.material.Fluids.WATER?state.inputTank.fill(f,a):0;
                if(a.execute()&&n>0){syncSteamPressure();markTransferChanged();}
                return n;}
            public FluidStack drain(FluidStack f,FluidAction a){return FluidStack.EMPTY;}
            public FluidStack drain(int m,FluidAction a){return FluidStack.EMPTY;}
        };
    }

    /**
     * Fluid output view, tanks [recipe output, coolant, steam] — the
     * coolant/steam tanks are the same physical tanks as in the input
     * view, which is why the combined controller capability
     * (PortHandlers.controllerFluids) de-duplicates to four tanks
     * instead of concatenating these two views. Drain-only: fill is
     * always rejected and {@code isFluidValid} says so.
     */
    public IFluidHandler fluidOutputHandler(){return new IFluidHandler(){
      public int getTanks(){return 3;}
      public FluidStack getFluidInTank(int t){return t==0?state.outputTank.getFluid():t==1?coolantTank.getFluid():t==2?steamTank.getFluid():FluidStack.EMPTY;}
      public int getTankCapacity(int t){return t==0?state.outputTank.getCapacity():t==1?coolantTank.getCapacity():t==2?steamTank.getCapacity():0;}
      public boolean isFluidValid(int t,FluidStack f){return false;}
      public int fill(FluidStack f,FluidAction a){return 0;}
      public FluidStack drain(FluidStack f,FluidAction a){if(!isTransferActive()||f==null||f.isEmpty())return FluidStack.EMPTY;FluidStack o=state.outputTank.drain(f,a);if(o.isEmpty())o=coolantTank.drain(f,a);if(o.isEmpty())o=steamTank.drain(f,a);if(a.execute()&&!o.isEmpty()){syncSteamPressure();markTransferChanged();}return o;}
      public FluidStack drain(int m,FluidAction a){if(!isTransferActive()||m<=0)return FluidStack.EMPTY;FluidStack o=state.outputTank.drain(m,a);if(o.isEmpty())o=coolantTank.drain(m,a);if(o.isEmpty())o=steamTank.drain(m,a);if(a.execute()&&!o.isEmpty()){syncSteamPressure();markTransferChanged();}return o;}
    };}
    public AcceleratorControllerBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistries.CONTROLLER_BE.get(), pos, state,
            new MachineState(4_000_000, 64_000, 250.0, 100_000.0), 4);
        // Datapack recipes decide which fluid they need (water by default);
        // tanks accept any fluid, processing checks the exact fluid id.
    }
    public net.minecraft.world.item.crafting.RecipeHolder<TransmutationRecipe>
            activeHolder() {
        return RecipeCatalog.byId(level, activeRecipeId);
    }
    public TransmutationRecipe activeRecipe() {
        var h = activeHolder(); return h == null ? null : h.value();
    }
    public net.minecraft.world.item.crafting.RecipeHolder<TransmutationRecipe>
            selectedHolder() {
        return RecipeCatalog.byId(level, selectedRecipeId);
    }
    public TransmutationRecipe selectedRecipe() {
        var h = selectedHolder(); return h == null ? null : h.value();
    }
    public String selectedRecipeId() { return selectedRecipeId; }
    public String activeRecipeId() { return activeRecipeId; }
    /** Server-validated selection (payload handler checks existence). */
    public void setSelectedRecipe(String id) {
        if (level == null || level.isClientSide) return;
        selectedRecipeId = id == null ? "" : id;
        lastImportantHash = Integer.MIN_VALUE; // force sync packet
        markDirtyNow();
    }
    public ProcessingLogic.Detail detail() { return detail; }
    /** Input stacks are never locked. The running recipe's inputs were
     *  consumed out of the slots into its snapshot at start, so anything
     *  still in an input slot is extra the player put there and must be
     *  removable mid-process — via the GUI (menu mayPickup), the item
     *  input port, and the direct controller capability alike. The
     *  consumed snapshot is unaffected by taking the remainder. */
    public boolean isInputLocked(ItemStack stack) {
        return false;
    }
    public int progressPercent() {
        TransmutationRecipe r = activeRecipe();
        return r == null ? 0 : Math.min(100, progressTicks * 100 / r.durationTicks());
    }
    @Override public MultiblockDefinition definition() {
        for (AcceleratorSize s : AcceleratorSize.values())
            if (s.size() == formedSize) return AcceleratorMultiblock.definition(s);
        return AcceleratorMultiblock.definition(AcceleratorSize.EXPERIMENTAL);
    }
    public int formedSize() { return formedSize; }
    public int formedHeight() { return formedHeight; }
    public int formedCoils() { return formedCoils; }
    public int controllerLeft() { return controllerLeft; }
    public int controllerDown() { return controllerDown; }
    public FreeSizeLogic.Stage validationStage() { return validationStage; }
    public int validationPercent() { return validationPercent; }
    public int missingCoils() { return missingCoils; }
    public boolean isValidating() { return validating; }
    public boolean isFormed() { return state.formed; }
    public int portCount(ComponentKind kind) { return portCounts.getOrDefault(kind, 0); }
    public void requestRevalidate() { revalidateRequested = true; }
    /**
     * Port/controller transfers may move items/fluid/energy only while
     * formed, loaded, not removed, and with no revalidation pending:
     * the tick between a glass/component break and the revalidation
     * that unforms the structure must not let a cached pipe handler
     * keep transferring (audit B1). Client side ignores the pending
     * flag (it never ticks revalidation; transfers are server-only).
     */
    public boolean isTransferActive() {
        return state.formed && !isRemoved() && level != null
            && level.isLoaded(worldPosition)
            && (level.isClientSide || (!revalidateRequested && !validating));
    }
    /** Continuous change: dirty-mark at most once per interval. */
    private void markDirty() {
        if (level == null || level.isClientSide) return;
        if (dirtyThrottle.mark(level.getGameTime(), false)) setChanged();
    }
    /** Discrete change: dirty-mark now, flushing any pending mark. */
    private void markDirtyNow() {
        if (level == null || level.isClientSide) return;
        dirtyThrottle.mark(level.getGameTime(), true);
        setChanged();
    }
    /** Flush a pending throttled mark if its interval elapsed. */
    private void flushDirtyIfDue() {
        if (level == null || level.isClientSide) return;
        if (dirtyThrottle.tick(level.getGameTime())) setChanged();
    }
    /** Best-effort flush before unload/removal. Skipped when our own
     *  chunk is already unloaded: setChanged would force-load it. */
    private void flushDirtyOnUnload() {
        if (level == null || level.isClientSide) return;
        if (level.isLoaded(worldPosition)
                && dirtyThrottle.flushNow(level.getGameTime()))
            setChanged();
    }
    @Override public void onLoad() {
        super.onLoad();
        synchronized (LOADED) { LOADED.add(this); }
    }
    @Override public void onChunkUnloaded() {
        flushDirtyOnUnload();
        synchronized (LOADED) { LOADED.remove(this); }
        super.onChunkUnloaded();
    }
    @Override public void setRemoved() {
        flushDirtyOnUnload();
        synchronized (LOADED) { LOADED.remove(this); }
        super.setRemoved();
    }
    /**
     * A block was broken or placed at {@code pos} (glass, interior,
     * component, anything): every loaded controller whose possible
     * footprint contains it revalidates next tick, so breaking glass
     * or obstructing the chamber unforms, and placing the last glass
     * or coil forms. Server side only; never touches unloaded chunks
     * (registered controllers are loaded by construction, and stale
     * entries are pruned instead of resolved).
     */
    public static void notifyStructureBlockChanged(Level level, BlockPos pos) {
        if (level == null || level.isClientSide) return;
        synchronized (LOADED) {
            LOADED.removeIf(c -> c.isRemoved() || c.level == null);
            // Other dimensions' controllers stay registered; they
            // are skipped below, not pruned.
            for (AcceleratorControllerBlockEntity c : LOADED) {
                BlockPos o = c.worldPosition;
                if (c.level == level
                        && c.getBlockState().hasProperty(
                            HorizontalDirectionalBlock.FACING)
                        && StructureBounds.contains(c.facingCode(),
                        pos.getX() - o.getX(), pos.getY() - o.getY(),
                        pos.getZ() - o.getZ()))
                    c.requestRevalidate();
            }
        }
    }
    /** A pipe/port transfer changed shared state: mark dirty so it saves
     *  (audit B5), coalesced by the throttle; sync packets stay
     *  throttled in syncIfChanged (B9). */
    public void markTransferChanged() { markDirty(); }
    /** Remember the builder as operator until someone opens the GUI. */
    private void adoptOperator(ServerPlayer nearest) {
        if (operatorUuid == null && nearest != null) {
            operatorUuid = nearest.getUUID();
            markDirtyNow();
        }
    }
    /** Server-side advancement grant for a controller event. */
    private void grantAdvancement(ResourceLocation advancement) {
        if (advancement == null
                || !(level instanceof ServerLevel serverLevel)) return;
        adoptOperator(AtomicForgeAdvancements.grantNearbyAndOperator(
            serverLevel, worldPosition, advancement, operatorUuid));
    }
    /**
     * Controller block broken (audit B2): drop everything it holds —
     * inventory, the active recipe's already-consumed inputs, and stored
     * water as buckets — then unlink/unform every component so no orphan
     * links or energised visuals remain (B4/B8). Guarded to run once.
     */
    public void onControllerRemoved() {
        if (level == null || level.isClientSide || contentsDropped) return;
        contentsDropped = true;
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (!stack.isEmpty()) drop(stack.copy());
            inventory.setStackInSlot(slot, ItemStack.EMPTY);
        }
        if (!activeRecipeId.isEmpty()) refundActive(true);
        // Pay any still-pending pre-1.0.6 upgrade refund here too, so
        // breaking the controller before its first tick loses nothing.
        dropLegacyUpgradeRefund();
        dropFluidBuckets(state.inputTank.getFluid());
        dropFluidBuckets(state.outputTank.getFluid()); dropFluidBuckets(coolantTank.getFluid()); dropFluidBuckets(steamTank.getFluid());
        state.inputTank.setFluid(net.neoforged.neoforge.fluids.FluidStack.EMPTY);
        state.outputTank.setFluid(net.neoforged.neoforge.fluids.FluidStack.EMPTY); coolantTank.setFluid(net.neoforged.neoforge.fluids.FluidStack.EMPTY); steamTank.setFluid(net.neoforged.neoforge.fluids.FluidStack.EMPTY); syncSteamPressure();
        List<BlockPos> cells = linkedCells;
        setFormedVisuals(cells, false);
        unlinkAll(cells);
        invalidateCapabilities(cells);
        linkedCells = List.of();
        portCounts.clear();
        formedSize = 0; formedHeight = 0; formedCoils = 0;
        validationStage = FreeSizeLogic.Stage.INVALID; validating = false;
        state.formed = false;
        state.status = MachineStatus.UNFORMED;
        markDirtyNow();
    }
    private void drop(ItemStack stack) {
        if (!stack.isEmpty())
            Containers.dropItemStack(level, worldPosition.getX() + 0.5,
                worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, stack);
    }
    private void dropFluidBuckets(FluidStack fluid) { /* fluids lost on break: no free buckets */ }
    /**
     * Return {@code amount} mB of a consumed fluid to its tank: steam
     * to the steam tank, cold/ice to the coolant tank, anything else
     * back to the recipe input tank it was consumed from. Returns the
     * remainder that did not fit (full tank, another fluid in the way,
     * or the fluid id no longer resolves) so the caller can keep it as
     * a pending refund instead of deleting it.
     */
    private int tryReturnFluid(String fluidId, int amount) {
        if (amount <= 0) return 0;
        ResourceLocation rl = ResourceLocation.tryParse(fluidId);
        if (rl == null) return amount;
        var fluid = BuiltInRegistries.FLUID.getOptional(rl).orElse(null);
        if (fluid == null
                || fluid == net.minecraft.world.level.material.Fluids.EMPTY)
            return amount;
        FluidStack stack = new FluidStack(fluid, amount);
        FluidTank tank = steamTank.isFluidValid(stack) ? steamTank
            : coolantTank.isFluidValid(stack) ? coolantTank
            : state.inputTank;
        int filled = tank.fill(stack, IFluidHandler.FluidAction.EXECUTE);
        if (filled > 0 && tank == steamTank) syncSteamPressure();
        return amount - Math.max(0, Math.min(amount, filled));
    }
    /** Record (merging by fluid id) a fluid refund still owed. */
    private void addPendingFluidRefund(String fluidId, int amount) {
        if (amount <= 0 || fluidId == null || fluidId.isEmpty()) return;
        StringBuilder out = new StringBuilder();
        boolean merged = false;
        for (String part : pendingFluidRefunds.split(";")) {
            if (part.isBlank()) continue;
            int eq = part.lastIndexOf('=');
            if (eq <= 0) continue;
            String id = part.substring(0, eq);
            int n; try { n = Integer.parseInt(part.substring(eq + 1)); }
            catch (Exception e) { continue; }
            if (n <= 0) continue;
            if (id.equals(fluidId)) {
                n = (int) Math.min(Integer.MAX_VALUE, (long) n + amount);
                merged = true;
            }
            if (out.length() > 0) out.append(';');
            out.append(id).append('=').append(n);
        }
        if (!merged) {
            if (out.length() > 0) out.append(';');
            out.append(fluidId).append('=').append(amount);
        }
        pendingFluidRefunds = out.toString();
    }
    /**
     * Pay out pending fluid refunds as tank space allows. Called every
     * server tick; entries that still do not fit stay pending (and
     * persisted), so a datapack reload can never delete consumed
     * fluid. Controller break keeps the separate documented policy:
     * stored fluids are lost, no free buckets.
     */
    private void retryPendingFluidRefunds() {
        if (pendingFluidRefunds.isEmpty()) return;
        StringBuilder out = new StringBuilder();
        for (String part : pendingFluidRefunds.split(";")) {
            if (part.isBlank()) continue;
            int eq = part.lastIndexOf('=');
            if (eq <= 0) continue;
            String id = part.substring(0, eq);
            int n; try { n = Integer.parseInt(part.substring(eq + 1)); }
            catch (Exception e) { continue; }
            if (n <= 0) continue;
            int remainder = tryReturnFluid(id, n);
            if (remainder > 0) {
                if (out.length() > 0) out.append(';');
                out.append(id).append('=').append(remainder);
            }
        }
        String updated = out.toString();
        if (!updated.equals(pendingFluidRefunds)) {
            pendingFluidRefunds = updated;
            markDirtyNow();
        }
    }
    /** Refund the active recipe's consumed snapshot exactly once.
     *  Used on controller break and when a datapack reload removes the
     *  active recipe, so consumed inputs are never silently lost.
     *  On reload ({@code dropDirectly == false}) the consumed fluid —
     *  any amount, not just whole buckets — goes back to its tank, or
     *  into the persistent pending refund if it does not fit yet. On
     *  break the fluid follows the stored-fluid policy (lost). */
    private void refundActive(boolean dropDirectly) {
        for (String part : activeConsumed.split(";")) {
            if (part.isBlank()) continue;
            int eq = part.lastIndexOf('=');
            if (eq <= 0) continue;
            Item it = item(part.substring(0, eq));
            int count; try{count=Integer.parseInt(part.substring(eq + 1));}catch(Exception e){continue;} if(count<=0||count>128)continue;
            ItemStack stack = new ItemStack(it, count);
            if (!dropDirectly) {
                // Back into input slots first, overflow drops.
                for (int s = 0; s < 2 && !stack.isEmpty(); s++)
                    stack = inventory.insertItem(s, stack, false);
            }
            if (!stack.isEmpty()) drop(stack);
        }
        if (activeFluidAmount > 0 && !activeFluidId.isEmpty()) {
            if (dropDirectly) {
                // Controller break: same policy as stored tank fluids.
                ResourceLocation rl =
                    ResourceLocation.tryParse(activeFluidId);
                if (rl != null) BuiltInRegistries.FLUID.getOptional(rl)
                    .ifPresent(fluid -> dropFluidBuckets(
                        new FluidStack(fluid, activeFluidAmount)));
            } else {
                int remainder = tryReturnFluid(activeFluidId,
                    activeFluidAmount);
                if (remainder > 0)
                    addPendingFluidRefund(activeFluidId, remainder);
            }
        }
        activeRecipeId = ""; activeConsumed = "";
        activeFluidId = ""; activeFluidAmount = 0; progressTicks = 0;
        progressRemainder = 0; steamBalanceMb = 0;
    }
    /** Force pipes to re-query capabilities after formation/link changes
     *  instead of keeping a stale cached handler (audit B1). */
    private void invalidateCapabilities(List<BlockPos> cells) {
        if (level == null || level.isClientSide) return;
        if (level.isLoaded(worldPosition))
            level.invalidateCapabilities(worldPosition);
        // Unloaded cells keep no live capability cache to invalidate,
        // and touching them could force-load their chunk.
        for (BlockPos pos : cells)
            if (level.isLoaded(pos)) level.invalidateCapabilities(pos);
    }
    @Override protected void machineTick() {
        dropLegacyUpgradeRefund();
        flushDirtyIfDue();
        tickValidation();
        formedParticles.tick(level);
        if (level == null || level.isClientSide) return;
        // Advancements, re-checked every 5 s while formed: covers rings
        // that were already formed before this update existed, steam
        // piped in from elsewhere, and players arriving after formation.
        // Awarding an earned criterion is a vanilla no-op.
        if (state.formed && tickCount % 100 == 0
                && level instanceof ServerLevel serverLevel) {
            for (var sizeAdvancement :
                    AtomicForgeAdvancements.forFormed(formedSize, formedCoils))
                adoptOperator(AtomicForgeAdvancements.grantNearbyAndOperator(
                    serverLevel, worldPosition, sizeAdvancement, operatorUuid));
            if (steamTank.getFluidAmount() > 0)
                AtomicForgeAdvancements.grantNearbyAndOperator(
                    serverLevel, worldPosition,
                    AtomicForgeAdvancements.STEAM_AGE, operatorUuid);
        }
        coolantAppliedThisTick = false;
        boolean running = processTick();
        if (!running) {
            // Coolant cools a hot formed machine even while idle or
            // paused (1.0.6 lane C): before this only a running tick
            // consumed coolant, so a hot machine with a full tank
            // barely cooled. Falls back to ambient drift when there
            // is no coolant, no scalding space, or it is already at
            // coolant temperature (no perpetual drain).
            if (!idleCoolingTick())
                state.temperature.driftToAmbient(
                    Math.max(0.05, state.temperature.current() * 0.0005));
            if (state.formed) {
                // Idle drain: formed chamber systems always draw a little.
                state.energy.consume(Math.min(
                    state.energy.getEnergyStored(),
                    CoolingLogic.idleDrainFePerTickAtSpeed(speedMultiplier())));
                syncSteamPressure();
            } else syncSteamPressure();
        }
    }
    /**
     * One idle/paused cooling tick: drain the usual per-tick coolant
     * amount (same rate formula and remainder as running, scalding
     * 1:1) and drop temperature by the full removal toward coolant
     * temperature. Returns false -- consuming nothing -- when cooling
     * is disabled, unformed, already cooled this tick, at/below
     * coolant temperature, short on coolant, or scalding-blocked.
     */
    private boolean idleCoolingTick() {
        if (coolantAppliedThisTick || !state.formed || formedSize == 0
                || !AtomicForgeConfig.ENABLE_COOLING.get()) {
            idleCoolingActive = false;
            return false;
        }
        String cid = coolantTank.getFluid().isEmpty() ? "" :
            BuiltInRegistries.FLUID.getKey(
                coolantTank.getFluid().getFluid()).toString();
        CoolingLogic.Kind kind = CoolingLogic.kindOf(cid);
        if (!CoolingLogic.wantsIdleCooling(state.temperature.current(),
                kind, idleCoolingActive)) {
            idleCoolingActive = false;
            return false;
        }
        idleCoolingActive = true;
        CoolingLogic.TickPlan plan = CoolingLogic.planTick(
            coolantRateMbPerSec(), coolantRemainderMilli);
        if (!CoolingLogic.canCool(coolantTank.getFluidAmount(), plan))
            return false;
        if (state.outputTank.fill(new FluidStack(
                    ThermalFluids.SCALDING.get(), plan.drainMb()),
                IFluidHandler.FluidAction.SIMULATE) < plan.drainMb())
            return false;
        coolantTank.drain(plan.drainMb(), IFluidHandler.FluidAction.EXECUTE);
        state.outputTank.fill(new FluidStack(
            ThermalFluids.SCALDING.get(), plan.drainMb()),
            IFluidHandler.FluidAction.EXECUTE);
        coolantRemainderMilli = plan.newRemainderMilli();
        coolantAppliedThisTick = true;
        state.temperature.set(CoolingLogic.tempAfterCoolingTickAtSpeed(
            state.temperature.current(), speedMultiplier(), kind,
            CoolingLogic.drainFractionAtSpeed(plan.drainMb(), speedMultiplier())));
        markDirty();
        return true;
    }
    private double progressRemainder = 0;
    /** Transactional processing. Returns true while actively running.
     *  Server-authoritative: recipes come from the server datapack
     *  catalogue, only the explicitly selected recipe can start, larger
     *  rings run smaller-ring recipes, and a too-small ring never runs. */
    private boolean processTick() {
        // Pay any fluid refund still owed from an earlier datapack
        // reload as soon as its tank has room (before anything else,
        // so even a paused/unformed controller settles the debt).
        retryPendingFluidRefunds();
        // Datapack reload removed/disabled the selected recipe: clear it
        // safely instead of running a stale definition.
        if (!selectedRecipeId.isEmpty() && selectedHolder() == null) {
            selectedRecipeId = ""; markDirtyNow();
        }
        // Active recipe removed mid-process: refund consumed inputs.
        if (!activeRecipeId.isEmpty() && activeHolder() == null) {
            refundActive(false); markDirtyNow();
        }
        TransmutationRecipe r = activeRecipe();
        if(r==null && !selectedRecipeId.isEmpty()){TransmutationRecipe sel0=selectedRecipe();boolean present=false;if(sel0!=null)for(int s=0;s<2;s++)if(sel0.input().matches(inventory.getStackInSlot(s)))present=true;if(!present){selectedRecipeId="";markDirtyNow();}}
        if(AtomicForgeConfig.REDSTONE_PAUSES.get() && level.hasNeighborSignal(worldPosition)){detail=ProcessingLogic.Detail.PAUSED_ENERGY;state.status=MachineStatus.PAUSED;return false;}
        // Exactly one recipe for the input: select it (unambiguous).
        // Multiple recipes: never auto-pick; player uses + list / JEI.
        if (r == null && selectedRecipeId.isEmpty()) {
            var matches = new java.util.LinkedHashMap<String, TransmutationRecipe>();
            for (int s2 = 0; s2 < 2; s2++)
                for (var h : RecipeCatalog.forInput(level, inventory.getStackInSlot(s2)))
                    matches.put(h.id().toString(), h.value());
            if (matches.size() == 1) {
                selectedRecipeId = matches.keySet().iterator().next();
                markDirtyNow();
            }
        }
        if (validating || revalidateRequested) {
            detail = ProcessingLogic.Detail.VALIDATING;
            if (r != null) state.status = MachineStatus.PAUSED;
            return false;
        }
        if (!state.formed) {
            detail = ProcessingLogic.Detail.INVALID;
            if (r != null) state.status = MachineStatus.PAUSED;
            return false;
        }
        if (r == null) {
            r = findStartableRecipe();
            if (r == null) {
                state.status = MachineStatus.IDLE;
                TransmutationRecipe sel = selectedRecipe();
                if (sel != null && formedSize < sel.minWidth())
                    detail = ProcessingLogic.Detail.RING_TOO_SMALL;
                else if (sel != null && formedCoils < sel.minCoils())
                    detail = ProcessingLogic.Detail.NEED_COILS;
                else if (sel != null && ingredientsPresent()
                        && state.pressure.current() < sel.requiredPressure())
                    detail = ProcessingLogic.Detail.PRESSURIZING;
                else
                    detail = ingredientsPresent() ? ProcessingLogic.Detail.READY
                        : ProcessingLogic.Detail.IDLE;
                return false;
            }
            consumeInputs(r); // only after every start condition passed
            activeRecipeId = selectedRecipeId; progressTicks = 0; progressRemainder = 0; steamBalanceMb = 0; playSound(SoundEvents.RESPAWN_ANCHOR_CHARGE,0.6f,0.9f);
            markDirtyNow();
        }
        if (!r.gatesMet(formedSize, formedCoils)) {
            detail = formedSize < r.minWidth()
                ? ProcessingLogic.Detail.RING_TOO_SMALL
                : ProcessingLogic.Detail.NEED_COILS;
            state.status = MachineStatus.PAUSED;
            return false;
        }
        ProcessingLogic.Decision decision = ProcessingLogic.decide(true,
            progressTicks, r.durationTicks(), state.energy.getEnergyStored(),
            effectiveEnergy(r), outputFits(r));
        detail = ProcessingLogic.detail(decision, true);
        switch (decision) {
            case PAUSE_OUTPUT -> {
                state.status = MachineStatus.BLOCKED; return false;
            }
            case COMPLETE -> {
                // Any steam debt (only possible from a pre-1.0.4 save:
                // shares are now paid before progress) is settled in
                // full before the output exists. Trickle = wait here.
                var settle = ProcessingLogic.planSteam(steamBalanceMb, 0,
                    steamTank.getFluidAmount());
                if (!settle.canRun()) {
                    detail = ProcessingLogic.Detail.PRESSURIZING;
                    state.status = MachineStatus.PAUSED; return false;
                }
                if (settle.drainMb() > 0)
                    steamTank.drain(settle.drainMb(), IFluidHandler.FluidAction.EXECUTE);
                steamBalanceMb = 0; syncSteamPressure();
                insertOutput(r.output().stack());
                r.waste().ifPresent(w -> insertOutput(w.stack()));
                // Advancements fire on the actual completion, after the
                // output exists. processTick only runs server-side.
                grantAdvancement(
                    AtomicForgeAdvancements.FIRST_TRANSMUTATION);
                if (AtomicForgeAdvancements.HEART_OF_THE_SEA_ITEM
                        .equals(r.output().id()))
                    grantAdvancement(
                        AtomicForgeAdvancements.HEART_OF_THE_SEA);
                activeRecipeId = ""; activeConsumed = "";
                activeFluidId = ""; activeFluidAmount = 0; progressTicks = 0;
                progressRemainder = 0;
                state.status = MachineStatus.IDLE;
                detail = ProcessingLogic.Detail.IDLE; markDirtyNow(); playSound(SoundEvents.EXPERIENCE_ORB_PICKUP,0.6f,1.2f); playSound(SoundEvents.AMETHYST_BLOCK_CHIME,0.7f,1.0f);
                return false;
            }
            case PAUSE_ENERGY -> {
                state.status = MachineStatus.PAUSED; return false;
            }
            default -> { }
        }
        syncSteamPressure();
        // Plan the whole tick before consuming anything: cooling
        // outcome, progress advance (tier speed x temperature
        // factor, capped at the remaining progress so the
        // final tick never overpays steam), then the steam share for
        // exactly that advance. If the tank cannot cover debt + share
        // the machine pauses having consumed nothing (trickle fix).
        CoolingLogic.TickPlan coolantPlan = null;
        boolean cooled = false;
        double tempAfter = state.temperature.current();
        if (AtomicForgeConfig.ENABLE_COOLING.get()) {
            overheatLatched = CoolingLogic.updateLatch(overheatLatched,
                state.temperature.current(), CoolingLogic.OVERHEAT_C, CoolingLogic.RESUME_C);
            // Coolant rate scales with speed: total coolant fixed.
            coolantPlan = CoolingLogic.planTick(coolantRateMbPerSec(),
                coolantRemainderMilli);
            cooled = CoolingLogic.canCool(coolantTank.getFluidAmount(), coolantPlan);
            if (cooled && state.outputTank.fill(new FluidStack(ThermalFluids.SCALDING.get(), coolantPlan.drainMb()),
                    IFluidHandler.FluidAction.SIMULATE) < coolantPlan.drainMb()) {
                detail = ProcessingLogic.Detail.PAUSED_SCALDING; state.status = MachineStatus.BLOCKED; return false;
            }
            String cid = coolantTank.getFluid().isEmpty() ? "" :
                BuiltInRegistries.FLUID.getKey(coolantTank.getFluid().getFluid()).toString();
            CoolingLogic.Kind kind = cooled
                ? CoolingLogic.kindOf(cid) : CoolingLogic.Kind.NONE;
            double drainFraction = cooled ? CoolingLogic.drainFractionAtSpeed(
                coolantPlan.drainMb(), speedMultiplier()) : 0.0;
            if (overheatLatched) {
                detail = ProcessingLogic.Detail.PAUSED_OVERHEAT; state.status = MachineStatus.PAUSED;
                if (cooled) { coolantTank.drain(coolantPlan.drainMb(), IFluidHandler.FluidAction.EXECUTE);
                    state.outputTank.fill(new FluidStack(ThermalFluids.SCALDING.get(), coolantPlan.drainMb()), IFluidHandler.FluidAction.EXECUTE);
                    coolantRemainderMilli = coolantPlan.newRemainderMilli();
                    coolantAppliedThisTick = true;
                    // Same removal model as idle cooling (no heat gen
                    // while latched), not the old flat 2C/tick.
                    state.temperature.set(CoolingLogic.tempAfterCoolingTickAtSpeed(
                        state.temperature.current(), speedMultiplier(), kind,
                        drainFraction)); markDirty(); }
                else state.temperature.driftToAmbient(0.2);
                return false;
            }
            tempAfter = CoolingLogic.tempAfterRunningTickAtSpeed(
                state.temperature.current(), speedMultiplier(), kind, drainFraction);
        }
        double remainingProgress = r.durationTicks() - progressTicks - progressRemainder;
        double advance = Math.min(remainingProgress,
            CoolingLogic.speedFactor(tempAfter) * speedMultiplier());
        // Fixed steam total = requiredPressure (20..100 bar) * 100 mB;
        // this tick's share is proportional to its progress advance,
        // so faster tiers drain steam proportionally faster
        // and the total never drops.
        var steamPlan = ProcessingLogic.planSteam(steamBalanceMb,
            ProcessingLogic.steamShareMb(r.requiredPressure(), advance, r.durationTicks()),
            steamTank.getFluidAmount());
        if (!steamPlan.canRun()) {
            detail = ProcessingLogic.Detail.PRESSURIZING;
            state.status = MachineStatus.PAUSED; return false;
        }
        if (!state.energy.consume(effectiveEnergy(r))) {
            detail = ProcessingLogic.Detail.PAUSED_ENERGY;
            state.status = MachineStatus.PAUSED; return false;
        }
        // All gates passed: apply coolant, temperature, steam, progress.
        if (coolantPlan != null) {
            if (cooled) { coolantTank.drain(coolantPlan.drainMb(), IFluidHandler.FluidAction.EXECUTE);
                state.outputTank.fill(new FluidStack(ThermalFluids.SCALDING.get(), coolantPlan.drainMb()), IFluidHandler.FluidAction.EXECUTE);
                coolantRemainderMilli = coolantPlan.newRemainderMilli();
                coolantAppliedThisTick = true; }
            state.temperature.set(tempAfter);
        }
        if (steamPlan.drainMb() > 0)
            steamTank.drain(steamPlan.drainMb(), IFluidHandler.FluidAction.EXECUTE);
        steamBalanceMb = steamPlan.newBalanceMb();
        syncSteamPressure();
        int prevProgress = progressTicks;
        if (advance >= remainingProgress - 1e-9) {
            progressTicks = r.durationTicks(); progressRemainder = 0;
        } else {
            progressRemainder += advance;
            int whole = (int) progressRemainder;
            progressRemainder -= whole;
            progressTicks += whole;
        }
        if(progressTicks/40 != prevProgress/40) playSound(SoundEvents.BEACON_AMBIENT,0.22f,1.0f+progressPercent()/100f); // hum rises as charge builds, once per 40 ticks
        detail = ProcessingLogic.Detail.PROCESSING;
        state.status = MachineStatus.RUNNING;
        markDirty();
        return true;
    }
    private boolean ingredientsPresent() {
        TransmutationRecipe r = selectedRecipe();
        if (r != null) return countInput(r) >= r.input().count();
        // No selection yet: ready means "pick a recipe for this input".
        for (int s = 0; s < 2; s++)
            if (!RecipeCatalog.forInput(level, inventory.getStackInSlot(s)).isEmpty())
                return true;
        return false;
    }
    private Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }
    private int countInput(TransmutationRecipe r) {
        int n = 0;
        for (int s = 0; s < 2; s++) {
            ItemStack st = inventory.getStackInSlot(s);
            if (r.input().matches(st)) n += st.getCount();
        }
        return n;
    }
    private boolean outputFits(TransmutationRecipe r) {
        String[] items = new String[2]; int[] counts = new int[2];
        for (int s = 0; s < 2; s++) {
            ItemStack st = inventory.getStackInSlot(2 + s);
            items[s] = st.isEmpty() ? "" :
                BuiltInRegistries.ITEM.getKey(st.getItem()).toString();
            counts[s] = st.getCount();
        }
        if (!ProcessingLogic.outputFits(items, counts, Math.min(64,r.output().stack().getMaxStackSize()),
                r.output().id(), r.output().count())) return false;
        if (r.waste().isEmpty()) return true;
        // Simulate output placed, then check waste fits in what remains.
        int remaining = r.output().count();
        for (int s = 0; s < 2 && remaining > 0; s++) {
            if (items[s].isEmpty()) {
                int put = Math.min(remaining, Math.min(64,r.output().stack().getMaxStackSize()));
                items[s] = r.output().id(); counts[s] = put; remaining -= put;
            } else if (items[s].equals(r.output().id())) {
                int put = Math.min(remaining, Math.min(64,r.output().stack().getMaxStackSize()) - counts[s]);
                counts[s] += put; remaining -= put;
            }
        }
        return ProcessingLogic.outputFits(items, counts, Math.min(64,r.waste().get().stack().getMaxStackSize()),
            r.waste().get().id(), r.waste().get().count());
    }
    /** Only the selected recipe may start: multiple recipes sharing an
     *  input never auto-pick an unintended transformation. */
    private TransmutationRecipe findStartableRecipe() {
        syncSteamPressure();
        TransmutationRecipe r = selectedRecipe();
        if (r == null) return null;
        if (!r.gatesMet(formedSize, formedCoils)) return null;
        if (countInput(r) < r.input().count()) return null;
        if (state.pressure.current() < r.requiredPressure()) return null;
        // Recipe temperature is a minimum chamber temperature (C): the
        // recipe may not start — and no input is consumed — below it.
        // Recipes without the field have no temperature gate. Pressure
        // stays steam-only; this does not change the steam cost.
        if (r.temperature().isPresent()
                && state.temperature.current() < r.temperature().get())
            return null;
        if (state.energy.getEnergyStored() < effectiveEnergy(r)) return null;
        if (r.fluidInput().isPresent()) {
            var f = r.fluidInput().get();
            if (state.inputTank.getFluidAmount() < f.amount()
                    || state.inputTank.getFluid().getFluid() != f.fluidType())
                return null;
        }
        if (!outputFits(r)) return null;
        return r;
    }
    private void consumeInputs(TransmutationRecipe r) {
        int remaining = r.input().count();
        StringBuilder snapshot = new StringBuilder();
        for (int s = 0; s < 2 && remaining > 0; s++) {
            ItemStack st = inventory.getStackInSlot(s);
            if (!r.input().matches(st)) continue;
            int take = Math.min(remaining, st.getCount());
            String id = BuiltInRegistries.ITEM.getKey(st.getItem()).toString();
            if (snapshot.length() > 0) snapshot.append(';');
            snapshot.append(id).append('=').append(take);
            st.shrink(take); remaining -= take;
            if (st.isEmpty()) inventory.setStackInSlot(s, ItemStack.EMPTY);
        }
        activeConsumed = snapshot.toString();
        if (r.fluidInput().isPresent()) {
            var f = r.fluidInput().get();
            state.inputTank.drain(f.amount(), IFluidHandler.FluidAction.EXECUTE);
            activeFluidId = f.fluid(); activeFluidAmount = f.amount();
        } else { activeFluidId = ""; activeFluidAmount = 0; }
    }
    private void insertOutput(ItemStack stack) {
        int remaining = stack.getCount(); Item item = stack.getItem();
        for (int s = 2; s < 4 && remaining > 0; s++) {
            ItemStack st = inventory.getStackInSlot(s);
            if (st.isEmpty()) {
                int put = Math.min(remaining, Math.min(64,stack.getMaxStackSize()));
                inventory.setStackInSlot(s, new ItemStack(item, put));
                remaining -= put;
            } else if (st.is(item)) {
                int put = Math.min(remaining, Math.min(64,stack.getMaxStackSize()) - st.getCount());
                st.grow(put); remaining -= put;
            }
        }
    }
    private int facingCode() {
        Direction f = getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        return switch (f) {
            case SOUTH -> 0; case NORTH -> 1; case EAST -> 2; case WEST -> 3;
            default -> 0;
        };
    }
    // ---- Free-size incremental validation (1.1.0, hardened 1.1.1) ----
    // Candidate boxes are inferred from frame blocks around the
    // controller: corner pillars left/right in its wall and frame
    // edges below/above it. Candidates are generated lazily, largest
    // first (audit item 1: the combination list is never built), and
    // each is checked cell by cell across ticks (config cap).
    // Processing and transfers pause while validating. A candidate
    // whose own footprint crosses an unloaded chunk is skipped, not
    // waited on, so a smaller fully-loaded box can still form
    // (audit item 2); the decision is deferred until a chunk-load
    // event (or a slow safety retry) if no loaded candidate forms
    // and the current formed box was not proven broken. Chunks are
    // never force-loaded.
    // Shell rule (collected 1.1.0 hole report): the shell must be
    // complete -- frame/coil/port/glass/controller, no air holes.
    // Glass is optional only in that another valid shell block may
    // fill the cell. Interior must be strict air (audit item 15).
    private FreeSizeLogic.CandidateIterator jobCandidates;
    private FreeSizeLogic.Dims jobCurrent;
    private long jobCursor = 0;
    private int jobMatched = 0, jobCoils = 0;
    private boolean jobConflict = false;
    private List<BlockPos> jobComponents = new ArrayList<>();
    private List<ComponentKind> jobKinds = new ArrayList<>();
    private int bestMatched = 0, bestTotal = 0, bestCoils = 0;
    private boolean jobConflictSeen = false;
    private int validationWaitTicks = 0;
    /** Frame scan crossed an unloaded chunk: a larger box may exist
     *  that this scan could not see. */
    private boolean jobScanIncomplete = false;
    /** At least one candidate was skipped for an unloaded footprint. */
    private boolean jobDeferredUnloaded = false;
    /** The exact currently-formed box was checked and failed, so a
     *  deferred larger candidate must not keep it alive. */
    private boolean jobFormedBoxDisproven = false;
    /** A formation decision is waiting on chunk loads; retried on
     *  ChunkEvent.Load near the controller, with a slow safety
     *  retry in case that event is ever missed. */
    private boolean validationDeferredChunks = false;
    private long deferredRetryTick = 0;
    private static final long DEFERRED_RETRY_TICKS = 1200;

    // Bounded integrity check (audit item 3): pistons, explosions,
    // fluids, commands and other non-player changes have no reliable
    // per-block event, so a formed box is rescanned incrementally --
    // at most INTEGRITY_CELLS_PER_TICK cells per tick, starting at
    // most once per INTEGRITY_INTERVAL_TICKS -- and any mismatch
    // (shell hole, interior obstruction, coil/component change)
    // requests a full revalidation. Event listeners for piston and
    // explosion changes only shorten the detection latency.
    private static final int INTEGRITY_CELLS_PER_TICK = 1024;
    private static final int INTEGRITY_INTERVAL_TICKS = 100;
    private long integrityCursor = -1; // -1 = idle
    private long integrityNextTick = 0;
    private int integrityCoils = 0, integrityComponents = 0;
    private long integrityHash = 0;
    private long formedComponentHash = 0;
    private boolean formedComponentHashKnown = false;

    private boolean claimedByOther(BlockPos pos) {
        if (level.isLoaded(pos)
                && level.getBlockEntity(pos) instanceof AcceleratorComponentBlockEntity be
                && be.controllerPos != null && !be.controllerPos.equals(worldPosition)) {
            AcceleratorControllerBlockEntity other = be.linkedController();
            if (other != null && other.state.formed
                    && other.linkedCells.contains(pos)) return true;
            be.unlink(be.controllerPos);
            level.invalidateCapabilities(pos);
        }
        return false;
    }

    /** Non-player block changes at several positions (explosion
     *  affected blocks, piston travel): one pass over loaded
     *  controllers, revalidating any whose possible footprint
     *  contains a changed position. Server side only. */
    public static void notifyStructureBlocksChanged(Level level,
            Iterable<BlockPos> positions) {
        if (level == null || level.isClientSide || positions == null) return;
        synchronized (LOADED) {
            LOADED.removeIf(c -> c.isRemoved() || c.level == null);
            for (AcceleratorControllerBlockEntity c : LOADED) {
                if (c.level != level
                        || !c.getBlockState().hasProperty(
                            HorizontalDirectionalBlock.FACING)) continue;
                BlockPos o = c.worldPosition;
                for (BlockPos pos : positions) {
                    if (StructureBounds.contains(c.facingCode(),
                            pos.getX() - o.getX(), pos.getY() - o.getY(),
                            pos.getZ() - o.getZ())) {
                        c.requestRevalidate();
                        break;
                    }
                }
            }
        }
    }

    /** A chunk loaded near a controller whose formation decision
     *  was deferred on unloaded chunks: retry now instead of at the
     *  slow safety interval. Only sets flags -- the chunk may not
     *  be FULL yet, and validation itself defers any candidate
     *  whose footprint is still unloaded, so this cannot deadlock
     *  or force-load. Server side only. */
    public static void notifyChunkLoaded(Level level, int chunkX, int chunkZ) {
        if (level == null || level.isClientSide) return;
        int centerX = chunkX * 16 + 8, centerZ = chunkZ * 16 + 8;
        synchronized (LOADED) {
            LOADED.removeIf(c -> c.isRemoved() || c.level == null);
            for (AcceleratorControllerBlockEntity c : LOADED) {
                if (c.level != level || !c.validationDeferredChunks) continue;
                // Possible footprint reaches at most the 128 config
                // cap from the controller; ignore distant chunks.
                if (Math.abs(centerX - c.worldPosition.getX()) > 144
                        || Math.abs(centerZ - c.worldPosition.getZ()) > 144)
                    continue;
                c.validationWaitTicks = 0;
                c.requestRevalidate();
            }
        }
    }

    /** Core calls this every 20 ticks; free-size validation is
     *  event-driven (block changes / load / GUI open) plus the
     *  bounded integrity scan in tickValidation, never an unbounded
     *  periodic full rescan of a large shell. */
    @Override public void revalidate() {
        if (level == null || level.isClientSide) return;
        if (revalidateRequested || validating) tickValidation();
        else if (!state.formed && tickCount % 100 == 1) {
            revalidateRequested = true;
            tickValidation();
        }
    }

    private void tickValidation() {
        if (level == null || level.isClientSide) return;
        if (validationWaitTicks > 0) { validationWaitTicks--; return; }
        if (!validating) {
            if (!revalidateRequested) {
                if (validationDeferredChunks
                        && level.getGameTime() >= deferredRetryTick) {
                    revalidateRequested = true;
                } else {
                    tickIntegrity();
                    return;
                }
            }
            revalidateRequested = false;
            if (!startValidation()) return; // waiting for chunks / finished invalid
        }
        int budget = Math.max(256, AtomicForgeConfig.VALIDATION_CELLS_PER_TICK.get());
        // Every candidate consumes at least one budget cell before it
        // can fail, defer or complete, so candidate transitions per
        // tick are bounded by the same budget.
        while (budget > 0 && validating) {
            if (jobCurrent == null) {
                if ((jobDeferredUnloaded || jobScanIncomplete)
                        && !jobFormedBoxDisproven) finishDeferredWaiting();
                else finishInvalid();
                return;
            }
            FreeSizeLogic.Dims d = jobCurrent;
            long volume = d.volume();
            if (jobCursor >= volume) {
                if (jobCoils >= AtomicForgeConfig.FREE_MIN_COILS.get() && !jobConflict) {
                    finishFormed(d);
                    return;
                }
                recordBest(d);
                nextCandidate();
                continue;
            }
            int w = d.width();
            long idx = jobCursor++;
            budget--;
            int x = (int) (idx % w);
            int z = (int) ((idx / w) % w);
            int y = (int) (idx / ((long) w * w));
            validationPercent = (int) Math.min(100, idx * 100 / Math.max(1, volume));
            double frac = volume == 0 ? 1 : (double) idx / volume;
            validationStage = frac < 0.25 ? FreeSizeLogic.Stage.CHECKING_FRAME
                : frac < 0.5 ? FreeSizeLogic.Stage.MEASURING
                : frac < 0.75 ? FreeSizeLogic.Stage.COUNTING_COILS
                : frac < 0.95 ? FreeSizeLogic.Stage.CHECKING_PORTS
                : FreeSizeLogic.Stage.CALCULATING;
            int[] o = AcceleratorLayout.rotate(facingCode(), x - d.left(), z - (w - 1));
            BlockPos pos = worldPosition.offset(o[0], y - d.down(), o[1]);
            if (!level.hasChunkAt(pos)) {
                // This candidate crosses an unloaded chunk: skip it
                // and try smaller candidates whose footprints are
                // loaded. Never force-load, never block on it.
                jobDeferredUnloaded = true;
                nextCandidate();
                continue;
            }
            BlockState st = level.getBlockState(pos);
            FreeSizeLogic.CellKind kind = FreeSizeLogic.kindAt(d, x, y, z);
            if (!cellOk(d, x, y, z, pos, st)) {
                recordBest(d);
                nextCandidate();
                continue;
            }
            jobMatched++;
            if (st.getBlock() instanceof AcceleratorComponentBlock b
                    && kind != FreeSizeLogic.CellKind.INTERIOR
                    && kind != FreeSizeLogic.CellKind.CONTROLLER) {
                jobComponents.add(pos);
                jobKinds.add(b.kind());
                if (b.kind() == ComponentKind.COIL) jobCoils++;
                jobConflict |= claimedByOther(pos);
            }
        }
    }

    /** One cell of a candidate/formed box. Edges are frame only;
     *  shell walls are glass/coil/port/frame; shell floor/roof are
     *  glass/coil/frame (ports stay on walls, as before); the
     *  interior is strict air. No air or replaceable holes anywhere
     *  in the shell, and no replaceable blocks in the chamber. */
    private boolean cellOk(FreeSizeLogic.Dims d, int x, int y, int z,
            BlockPos pos, BlockState st) {
        return switch (FreeSizeLogic.kindAt(d, x, y, z)) {
            case CONTROLLER -> pos.equals(worldPosition);
            case EDGE -> st.is(ModRegistries.STRUCTURAL_FRAME.get());
            case INTERIOR -> st.isAir();
            case SHELL_WALL -> st.is(ModRegistries.ATOMIC_GLASS.get())
                || ModRegistries.isCoilOrPort(st)
                || st.is(ModRegistries.STRUCTURAL_FRAME.get());
            case SHELL_FLOOR_ROOF -> st.is(ModRegistries.ATOMIC_GLASS.get())
                || st.is(ModRegistries.STRUCTURAL_FRAME.get())
                || (st.getBlock() instanceof AcceleratorComponentBlock b
                    && b.kind() == ComponentKind.COIL);
        };
    }

    /** Incremental rescan of the formed box; see the integrity
     *  fields above. Runs only while formed and idle, at most
     *  INTEGRITY_CELLS_PER_TICK cells per tick. An unloaded cell
     *  aborts the scan and preserves the formed state (the chunk
     *  load event retries the decision); a loaded mismatch
     *  requests full revalidation, which unforms or reforms. */
    private void tickIntegrity() {
        if (!state.formed || formedSize == 0 || formedHeight == 0
                || validationStage == FreeSizeLogic.Stage.WAITING_CHUNKS)
            return;
        long now = level.getGameTime();
        if (integrityCursor < 0) {
            if (now < integrityNextTick) return;
            integrityCursor = 0;
            integrityCoils = 0;
            integrityComponents = 0;
            integrityHash = 0;
        }
        FreeSizeLogic.Dims d = new FreeSizeLogic.Dims(controllerLeft,
            formedSize - 1 - controllerLeft, controllerDown,
            formedHeight - 1 - controllerDown);
        if (d.right() < 1 || d.up() < 1) {
            integrityCursor = -1;
            requestRevalidate();
            return;
        }
        int w = d.width();
        long volume = d.volume();
        int budget = INTEGRITY_CELLS_PER_TICK;
        while (budget-- > 0 && integrityCursor < volume) {
            long idx = integrityCursor;
            int x = (int) (idx % w);
            int z = (int) ((idx / w) % w);
            int y = (int) (idx / ((long) w * w));
            int[] o = AcceleratorLayout.rotate(facingCode(), x - d.left(), z - (w - 1));
            BlockPos pos = worldPosition.offset(o[0], y - d.down(), o[1]);
            if (!level.hasChunkAt(pos)) {
                integrityCursor = -1;
                integrityNextTick = now + INTEGRITY_INTERVAL_TICKS;
                validationDeferredChunks = true;
                deferredRetryTick = now + DEFERRED_RETRY_TICKS;
                return;
            }
            BlockState st = level.getBlockState(pos);
            if (!cellOk(d, x, y, z, pos, st)) {
                integrityCursor = -1;
                integrityNextTick = now + INTEGRITY_INTERVAL_TICKS;
                requestRevalidate();
                return;
            }
            FreeSizeLogic.CellKind kind = FreeSizeLogic.kindAt(d, x, y, z);
            if (st.getBlock() instanceof AcceleratorComponentBlock b
                    && kind != FreeSizeLogic.CellKind.INTERIOR
                    && kind != FreeSizeLogic.CellKind.CONTROLLER) {
                integrityComponents++;
                if (b.kind() == ComponentKind.COIL) integrityCoils++;
                integrityHash = componentHash(integrityHash, pos, b.kind());
            }
            integrityCursor++;
        }
        if (integrityCursor >= volume) {
            integrityCursor = -1;
            integrityNextTick = now + INTEGRITY_INTERVAL_TICKS;
            if (integrityCoils != formedCoils
                    || integrityComponents != linkedCells.size()
                    || (formedComponentHashKnown
                        && integrityHash != formedComponentHash)) {
                requestRevalidate();
            } else if (!formedComponentHashKnown) {
                // Formed state restored without a hash: adopt the
                // first clean scan as the baseline.
                formedComponentHash = integrityHash;
                formedComponentHashKnown = true;
            }
        }
    }

    private static long componentHash(long hash, BlockPos pos, ComponentKind kind) {
        hash = hash * 31 + pos.asLong();
        return hash * 31 + kind.ordinal();
    }

    private void recordBest(FreeSizeLogic.Dims d) {
        int totalCells = (int) Math.min(Integer.MAX_VALUE, d.volume());
        if (bestTotal == 0 || (double) jobMatched / Math.max(1, totalCells)
                > (double) bestMatched / Math.max(1, bestTotal)) {
            bestMatched = jobMatched;
            bestTotal = totalCells;
        }
        bestCoils = Math.max(bestCoils, jobCoils);
        jobConflictSeen |= jobConflict;
        if (state.formed && d.width() == formedSize
                && d.height() == formedHeight && d.left() == controllerLeft
                && d.down() == controllerDown)
            jobFormedBoxDisproven = true;
    }

    private void nextCandidate() {
        jobCurrent = jobCandidates != null && jobCandidates.hasNext()
            ? jobCandidates.next() : null;
        jobCursor = 0;
        jobMatched = 0;
        jobCoils = 0;
        jobConflict = false;
        jobComponents = new ArrayList<>();
        jobKinds = new ArrayList<>();
    }

    /** @return true if a job is now running. */
    private boolean startValidation() {
        int code = facingCode();
        int maxW = Math.max(AtomicForgeConfig.FREE_MIN_WIDTH.get(),
            FreeSizeLogic.clampMaxWidth(AtomicForgeConfig.FREE_MAX_WIDTH.get()));
        int maxH = Math.max(AtomicForgeConfig.FREE_MIN_HEIGHT.get(),
            FreeSizeLogic.clampMaxHeight(AtomicForgeConfig.FREE_MAX_HEIGHT.get()));
        FrameScan lefts = frameDistances(code, -1, 0, 0, maxW - 2);
        FrameScan rights = frameDistances(code, 1, 0, 0, maxW - 2);
        FrameScan downs = frameDistances(code, 0, 0, -1, maxH - 2);
        FrameScan ups = frameDistances(code, 0, 0, 1, maxH - 2);
        jobScanIncomplete = lefts.incomplete() || rights.incomplete()
            || downs.incomplete() || ups.incomplete();
        jobDeferredUnloaded = false;
        jobFormedBoxDisproven = false;
        jobCandidates = FreeSizeLogic.candidateIterator(
            lefts.distances(), rights.distances(),
            downs.distances(), ups.distances(),
            AtomicForgeConfig.FREE_MIN_WIDTH.get(), maxW,
            AtomicForgeConfig.FREE_MIN_HEIGHT.get(), maxH,
            formedSize, formedHeight);
        bestMatched = 0; bestTotal = 0; bestCoils = 0; jobConflictSeen = false;
        nextCandidate();
        if (jobCurrent == null) {
            if (jobScanIncomplete) {
                // No candidate in the loaded area, but the scan
                // crossed unloaded chunks: a box may exist there.
                // Preserve the prior formed state and retry on
                // chunk load (slow ray rescan as a safety net).
                finishDeferredWaiting();
                validationWaitTicks = 100;
                revalidateRequested = true;
            } else {
                finishInvalid();
            }
            return false;
        }
        validating = true;
        validationStage = FreeSizeLogic.Stage.CHECKING_FRAME;
        validationPercent = 0;
        detail = ProcessingLogic.Detail.VALIDATING;
        return true;
    }

    private record FrameScan(List<Integer> distances, boolean incomplete) {}

    /** Frame distances in one direction from the controller. Local
     *  dx is lateral in the controller wall; dy vertical. Positions
     *  in unloaded chunks are skipped (never force-loaded) and
     *  reported via {@code incomplete}; frame blocks found in
     *  loaded chunks on either side of the gap are still returned,
     *  so a smaller loaded box is not blocked by a distant
     *  unloaded part of the scan radius. */
    private FrameScan frameDistances(int code, int localDx, int localDz,
            int dy, int maxDist) {
        List<Integer> out = new ArrayList<>();
        boolean incomplete = false;
        for (int dist = 1; dist <= maxDist; dist++) {
            int[] o = AcceleratorLayout.rotate(code, localDx * dist, localDz * dist);
            BlockPos pos = worldPosition.offset(o[0], dy * dist, o[1]);
            if (!level.hasChunkAt(pos)) {
                incomplete = true;
                continue;
            }
            if (level.getBlockState(pos).is(ModRegistries.STRUCTURAL_FRAME.get()))
                out.add(dist);
        }
        return new FrameScan(out, incomplete);
    }

    /** No loaded candidate formed, but unloaded chunks may hide a
     *  valid (larger) box and the current formed box was not proven
     *  broken: preserve formed state/links and retry when a nearby
     *  chunk loads. */
    private void finishDeferredWaiting() {
        validating = false;
        jobCandidates = null;
        jobCurrent = null;
        integrityCursor = -1;
        validationDeferredChunks = true;
        deferredRetryTick = level.getGameTime() + DEFERRED_RETRY_TICKS;
        if (validationStage != FreeSizeLogic.Stage.WAITING_CHUNKS) {
            validationStage = FreeSizeLogic.Stage.WAITING_CHUNKS;
            validationPercent = 0;
            markDirtyNow();
        }
    }

    private void finishFormed(FreeSizeLogic.Dims d) {
        boolean wasFormed = state.formed;
        int prevWidth = formedSize, prevHeight = formedHeight, prevCoils = formedCoils;
        List<BlockPos> before = linkedCells;
        List<BlockPos> components = List.copyOf(jobComponents);
        matched = jobMatched;
        total = (int) Math.min(Integer.MAX_VALUE, d.volume());
        portCounts.clear();
        portCounts.putAll(PortCounter.count(jobKinds));
        formedSize = d.width();
        formedHeight = d.height();
        formedCoils = jobCoils;
        controllerLeft = d.left();
        controllerDown = d.down();
        missingCoils = 0;
        validating = false;
        jobCandidates = null;
        jobCurrent = null;
        // A smaller loaded box formed while a larger candidate or
        // part of the scan was unloaded: keep working, but retry
        // when chunks load so the larger box can take over.
        validationDeferredChunks = jobDeferredUnloaded || jobScanIncomplete;
        deferredRetryTick = level.getGameTime() + DEFERRED_RETRY_TICKS;
        integrityCursor = -1;
        integrityNextTick = level.getGameTime() + INTEGRITY_INTERVAL_TICKS
            + (worldPosition.hashCode() & 63);
        long hash = 0;
        for (int i = 0; i < jobComponents.size(); i++)
            hash = componentHash(hash, jobComponents.get(i), jobKinds.get(i));
        formedComponentHash = hash;
        formedComponentHashKnown = true;
        validationStage = FreeSizeLogic.Stage.FORMED;
        validationPercent = 100;
        state.formed = true;
        if (activeRecipe() == null) state.status = MachineStatus.IDLE;
        List<BlockPos> orphans = Membership.orphans(before, components);
        if (!orphans.isEmpty()) {
            setFormedVisuals(orphans, false);
            unlinkAll(orphans);
            invalidateCapabilities(orphans);
        }
        linkAll(components);
        if (!wasFormed) {
            formedParticles.start(components);
            playSound(SoundEvents.BEACON_ACTIVATE, 0.8f, 1.0f);
            playSound(SoundEvents.CONDUIT_ACTIVATE, 0.5f, 0.8f);
        }
        if (!wasFormed || prevWidth != formedSize
                || prevHeight != formedHeight || prevCoils != formedCoils)
            for (var adv : AtomicForgeAdvancements.forFormed(formedSize, formedCoils))
                grantAdvancement(adv);
        setFormedVisuals(components, true);
        if (!wasFormed || Membership.changed(before, components))
            invalidateCapabilities(components);
        markDirtyNow();
    }

    private void finishInvalid() {
        boolean wasFormed = state.formed;
        List<BlockPos> before = linkedCells;
        matched = bestMatched;
        total = bestTotal;
        missingCoils = Math.max(0,
            AtomicForgeConfig.FREE_MIN_COILS.get() - bestCoils);
        validating = false;
        jobCandidates = null;
        jobCurrent = null;
        validationDeferredChunks = false;
        integrityCursor = -1;
        formedComponentHashKnown = false;
        validationStage = FreeSizeLogic.Stage.INVALID;
        validationPercent = 0;
        portCounts.clear();
        formedParticles.stop();
        if (wasFormed) playSound(SoundEvents.BEACON_DEACTIVATE, 0.7f, 1.0f);
        setFormedVisuals(before, false);
        unlinkAll(before);
        if (wasFormed || !before.isEmpty()) invalidateCapabilities(before);
        formedSize = 0; formedHeight = 0; formedCoils = 0;
        state.formed = false;
        state.status = jobConflictSeen ? MachineStatus.ERROR : MachineStatus.UNFORMED;
        linkedCells = List.of();
        markDirtyNow();
    }

    /** Coil placement feedback (ChatGPT addition): explain invalid
     *  coil spots relative to a formed structure. Server side. */
    public static void notifyCoilPlaced(Level level, BlockPos pos, Player player) {
        if (level == null || level.isClientSide || player == null) return;
        synchronized (LOADED) {
            for (AcceleratorControllerBlockEntity c : LOADED) {
                if (c.level != level || !c.state.formed || c.formedSize == 0) continue;
                int code = c.facingCode();
                int dx = pos.getX() - c.worldPosition.getX();
                int dy = pos.getY() - c.worldPosition.getY();
                int dz = pos.getZ() - c.worldPosition.getZ();
                int localX, localZ;
                switch (code) {
                    case 0 -> { localX = dx; localZ = dz; }
                    case 1 -> { localX = -dx; localZ = -dz; }
                    case 2 -> { localX = -dz; localZ = dx; }
                    default -> { localX = dz; localZ = -dx; }
                }
                int x = localX + c.controllerLeft;
                int z = localZ + c.formedSize - 1;
                int y = dy + c.controllerDown;
                boolean inside = x >= 0 && x < c.formedSize
                    && z >= 0 && z < c.formedSize
                    && y >= 0 && y < c.formedHeight;
                if (inside) {
                    var kind = FreeSizeLogic.kindAt(new FreeSizeLogic.Dims(
                        c.controllerLeft, c.formedSize - 1 - c.controllerLeft,
                        c.controllerDown, c.formedHeight - 1 - c.controllerDown), x, y, z);
                    if (kind == FreeSizeLogic.CellKind.INTERIOR)
                        player.displayClientMessage(Component.literal(
                            "Coil inside central chamber - coils go in walls, floor or roof"), true);
                    else if (kind == FreeSizeLogic.CellKind.EDGE)
                        player.displayClientMessage(Component.literal(
                            "Coil on a frame edge - edges must stay structural frame"), true);
                    return;
                }
                boolean adjacent = x >= -1 && x <= c.formedSize
                    && z >= -1 && z <= c.formedSize
                    && y >= -1 && y <= c.formedHeight;
                if (adjacent) {
                    player.displayClientMessage(Component.literal(
                        "Coil outside accelerator boundary"), true);
                    return;
                }
            }
        }
    }

    private void linkAll(List<BlockPos> cells) {
        linkedCells = List.copyOf(cells);
        for (BlockPos pos : cells)
            if (level.isLoaded(pos)
                    && level.getBlockEntity(pos) instanceof AcceleratorComponentBlockEntity be)
                be.link(worldPosition);
    }
    private void unlinkAll(List<BlockPos> cells) {
        for (BlockPos pos : cells)
            if (level != null && level.isLoaded(pos)
                    && level.getBlockEntity(pos) instanceof AcceleratorComponentBlockEntity be)
                be.unlink(worldPosition);
    }
    private void setFormedVisuals(List<BlockPos> cells, boolean formed) {
        BlockState self = getBlockState();
        if (self.hasProperty(AcceleratorControllerBlock.FORMED)
                && self.getValue(AcceleratorControllerBlock.FORMED) != formed)
            level.setBlock(worldPosition,
                self.setValue(AcceleratorControllerBlock.FORMED, formed), 3);
        for (BlockPos pos : cells) {
            if (!level.isLoaded(pos)) continue;
            BlockState st = level.getBlockState(pos);
            if (st.hasProperty(AcceleratorComponentBlock.FORMED)
                    && st.getValue(AcceleratorComponentBlock.FORMED) != formed)
                level.setBlock(pos,
                    st.setValue(AcceleratorComponentBlock.FORMED, formed), 3);
        }
    }
    /**
     * Block-entity sync packets, throttled (audit B9): immediate only when
     * something structural changes (formed/status/size/ports/recipe),
     * otherwise at most one packet per 10 ticks and only when the
     * quantised values actually moved. The open GUI still gets live
     * values every tick through ContainerData data slots.
     */
    @Override public void syncIfChanged() {
        if (level == null || level.isClientSide) return;
        int important = formedSize * 31 + formedHeight * 17 + formedCoils * 13
            + controllerLeft * 7 + controllerDown * 3 + validationStage.ordinal() * 101
            + validationPercent + missingCoils * 19 + (state.formed ? 1 : 0) * 7
            + state.status.ordinal() * 13 + detail.ordinal() * 101 + activeRecipeId.hashCode() * 31
            + selectedRecipeId.hashCode();
        for (ComponentKind k : ComponentKind.values())
            if (k.isPort()) important = important * 31 + portCount(k);
        int h = important * 31 + matched * 7 + total
            + progressPercent() * 17
            + state.energy.getEnergyStored() / 1000
            + state.inputTank.getFluidAmount() / 100
            + state.outputTank.getFluidAmount() / 100
            // Coolant/steam levels drive the hologram storage effect;
            // without these a coolant-only change while idle (temp
            // already settled) never reached the client.
            + coolantTank.getFluidAmount() / 100
            + steamTank.getFluidAmount() / 100
            + (int) state.temperature.current()
            + (int) (state.pressure.current() * 10);
        boolean structural = important != lastImportantHash;
        if (h == lastExtraHash && !structural) return;
        if (!structural && tickCount - lastPacketTick < 10) return;
        lastImportantHash = important;
        lastExtraHash = h;
        lastPacketTick = tickCount;
        // No setChanged here: the state change behind this packet was
        // already dirty-marked (forced or throttled) where it happened.
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }
    /** GUI data (20), short-safe encoding (see GuiEncoding):
     *  0 energyHigh 1 capHigh 2 pressureX10 3 tempX10 4 formed 5 status
     *  6 size 7 energyPorts 8 itemIn 9 itemOut 10 fluidIn 11 fluidOut
     *  12 inFluid/10 13 inCap/10 14 outFluid/10 15 matchedPct
     *  16 progressPct 17 recipeIndex+1 18 outCap/10 19 energyLow
     *  Client side: set() stores synced values, get() returns the cache.
     *  (Phase 2 bug: set() was a no-op and the client menu read the client
     *  block entity's never-synced portCounts, so counts showed zero.) */
    public final ContainerData guiData = new ContainerData() {
        public int get(int i) {
            if (level != null && level.isClientSide)
                return i >= 0 && i < guiCache.length ? guiCache[i] : 0;
            TransmutationRecipe r = activeRecipe();
            TransmutationRecipe sel = selectedRecipe();
            return switch (i) {
                case 0 -> GuiEncoding.energyHigh(state.energy.getEnergyStored());
                case 1 -> GuiEncoding.energyHigh(state.energy.getMaxEnergyStored());
                case 2 -> (int) (state.pressure.current() * 10);
                case 3 -> (int) state.temperature.current() / 1000;
                case 4 -> state.formed ? 1 : 0;
                case 5 -> state.status.ordinal();
                case 6 -> formedSize;
                case 7 -> portCount(ComponentKind.ENERGY_PORT);
                case 8 -> portCount(ComponentKind.ITEM_INPUT_PORT);
                case 9 -> portCount(ComponentKind.ITEM_OUTPUT_PORT);
                case 10 -> portCount(ComponentKind.FLUID_INPUT_PORT);
                case 11 -> portCount(ComponentKind.FLUID_OUTPUT_PORT);
                case 12 -> GuiEncoding.fluid(state.inputTank.getFluidAmount());
                case 13 -> GuiEncoding.fluid(state.inputTank.getCapacity());
                case 14 -> GuiEncoding.fluid(state.outputTank.getFluidAmount());
                case 15 -> total == 0 ? 0 : matched * 100 / total;
                case 16 -> progressPercent();
                case 17 -> r == null ? 0 : 1; // active flag; ids sync via update tag
                case 18 -> GuiEncoding.fluid(state.outputTank.getCapacity());
                case 19 -> GuiEncoding.energyLow(state.energy.getEnergyStored());
                case 20 -> detail.ordinal();
                case 21 -> r != null ? effectiveEnergy(r)
                    : sel != null ? effectiveEnergy(sel) : 0;
                case 22 -> sel == null ? 0 : sel.minWidth();
                case 23 -> sel == null ? 0 : sel.category().ordinal() + 1;
                case 24 -> GuiEncoding.fluid(coolantTank.getFluidAmount());
                case 25 -> GuiEncoding.fluid(coolantTank.getCapacity());
                case 26 -> coolantTank.getFluid().isEmpty() ? 0 :
                    CoolingLogic.kindOf(BuiltInRegistries.FLUID.getKey(coolantTank.getFluid().getFluid()).toString()).code;
                case 27 -> coolantRateMbPerSec();
                case 28 -> overheatLatched ? 1 : 0;
                case 29 -> formedCoils; // was packed upgrade levels pre-1.0.6
                case 30 -> level!=null&&level.hasNeighborSignal(worldPosition)?1:0;
                case 31 -> (int) state.temperature.current() % 1000;
                case 32 -> GuiEncoding.fluid(steamTank.getFluidAmount());
                case 33 -> GuiEncoding.fluid(steamTank.getCapacity());
                case 34 -> formedHeight;
                case 35 -> formedCoils;
                case 36 -> (int) Math.round(speedMultiplier() * 100);
                case 37 -> validationStage.ordinal();
                case 38 -> validationPercent;
                case 39 -> missingCoils;
                case 40 -> sel == null ? 0 : sel.minWidth();
                case 41 -> sel == null ? 0 : sel.minCoils();
                case 42 -> sel == null ? 0
                    : (int) Math.round(sel.durationTicks() / speedMultiplier() / 2.0);
                case 43 -> coolantRateMbPerSec();
                case 44 -> sel == null ? 0 : (int) (sel.steamTotalMb() / 10);
                case 45 -> controllerLeft;
                case 46 -> controllerDown;
                case 47 -> AtomicForgeConfig.FREE_MIN_COILS.get();
                default -> 0;
            };
        }
        public void set(int i, int v) {
            if (i >= 0 && i < guiCache.length) guiCache[i] = v;
        }
        public int getCount() { return GuiEncoding.COUNT; }
    };
    public void openGui(Player player) {
        requestRevalidate();
        if (player instanceof ServerPlayer sp) {
            // Whoever runs this controller gets its advancement credit.
            if (!sp.getUUID().equals(operatorUuid)) {
                operatorUuid = sp.getUUID();
                setChanged();
            }
            sp.openMenu(this, buf -> buf.writeBlockPos(worldPosition));
        }
    }
    @Override public Component getDisplayName() {
        return Component.translatable("block.atomicforge.accelerator_controller");
    }
    @Nullable @Override public AbstractContainerMenu createMenu(
            int id, Inventory inv, Player player) {
        return new AcceleratorMenu(id, inv, this);
    }
    @Override protected void saveAdditional(CompoundTag t, HolderLookup.Provider p) {
        super.saveAdditional(t, p);
        t.putInt("formedSize", formedSize);
        t.putInt("formedHeight", formedHeight);
        t.putInt("formedCoils", formedCoils);
        t.putInt("controllerLeft", controllerLeft);
        t.putInt("controllerDown", controllerDown);
        t.putInt("validationStage", validationStage.ordinal());
        t.putInt("missingCoils", missingCoils);
        if (operatorUuid != null) t.putUUID("operatorUuid", operatorUuid);
        t.putInt("matched", matched); t.putInt("total", total);
        for (ComponentKind k : ComponentKind.values())
            if (k.isPort()) t.putInt("ports_" + k.name(), portCount(k));
        long[] cells = linkedCells.stream().mapToLong(BlockPos::asLong).toArray();
        t.putLongArray("linkedCells", cells);
        t.putString("activeRecipe", activeRecipeId);
        t.putString("selectedRecipe", selectedRecipeId);
        t.putString("activeConsumed", activeConsumed);
        t.putString("activeFluidId", activeFluidId);
        t.putInt("activeFluidAmount", activeFluidAmount);
        if (!pendingFluidRefunds.isEmpty())
            t.putString("pendingFluidRefunds", pendingFluidRefunds);
        t.putInt("progressTicks", progressTicks);
        t.putInt("detail", detail.ordinal());
        t.putDouble("progressRemainder", progressRemainder);
        t.put("coolantTank", coolantTank.writeToNBT(p, new CompoundTag()));
        t.put("steamTank", steamTank.writeToNBT(p, new CompoundTag())); t.putDouble("steamBalanceMb", steamBalanceMb);
        t.putBoolean("overheatLatched", overheatLatched);
        t.putInt("coolantRemainderMilli", coolantRemainderMilli);
        // Pending pre-1.0.6 upgrade refund only; the old installed-level
        // keys are never written again, so they cannot be re-read.
        if (legacyRefundSpeed>0) t.putInt("legacyRefundSpeed", legacyRefundSpeed);
        if (legacyRefundEfficiency>0) t.putInt("legacyRefundEfficiency", legacyRefundEfficiency);
        if (legacyRefundCoolant>0) t.putInt("legacyRefundCoolant", legacyRefundCoolant);
    }
    @Override protected void loadAdditional(CompoundTag t, HolderLookup.Provider p) {
        super.loadAdditional(t, p);
        formedSize = t.getInt("formedSize");
        formedHeight = t.getInt("formedHeight");
        formedCoils = t.getInt("formedCoils");
        controllerLeft = t.getInt("controllerLeft");
        controllerDown = t.getInt("controllerDown");
        validationStage = FreeSizeLogic.Stage.byCode(t.getInt("validationStage"));
        missingCoils = t.getInt("missingCoils");
        // Old saves have no height/coils: derive classic height so the
        // hologram/GUI are sane until the first revalidation lands.
        if (formedHeight == 0 && formedSize > 0)
            formedHeight = formedSize == 7 ? 5 : formedSize == 11 ? 7 : formedSize == 16 ? 9 : 0;
        if (controllerLeft == 0 && formedSize > 0) controllerLeft = (formedSize - 1) / 2;
        if (controllerDown == 0 && formedSize > 0) controllerDown = 1;
        operatorUuid = t.hasUUID("operatorUuid")
            ? t.getUUID("operatorUuid") : null;
        matched = t.getInt("matched"); total = t.getInt("total");
        portCounts.clear();
        for (ComponentKind k : ComponentKind.values())
            if (k.isPort()) portCounts.put(k, t.getInt("ports_" + k.name()));
        List<BlockPos> cells = new ArrayList<>();
        for (long v : t.getLongArray("linkedCells")) cells.add(BlockPos.of(v));
        linkedCells = List.copyOf(cells);
        activeRecipeId = t.getString("activeRecipe");
        selectedRecipeId = t.getString("selectedRecipe");
        activeConsumed = t.getString("activeConsumed");
        activeFluidId = t.getString("activeFluidId");
        activeFluidAmount = t.getInt("activeFluidAmount");
        pendingFluidRefunds = t.getString("pendingFluidRefunds");
        progressTicks = t.getInt("progressTicks");
        detail = ProcessingLogic.Detail.byCode(t.getInt("detail"));
        progressRemainder = t.getDouble("progressRemainder");
        if (!Double.isFinite(progressRemainder) || progressRemainder < 0 || progressRemainder >= 1)
            progressRemainder = 0;
        if (t.contains("coolantTank")) coolantTank.readFromNBT(p, t.getCompound("coolantTank"));
        if (t.contains("steamTank")) steamTank.readFromNBT(p, t.getCompound("steamTank"));
        // Pre-1.0.4 saves stored unpaid accrued steam as a positive
        // remainder while progress ran anyway; migrate it to debt so
        // it is paid before further progress/completion, not forgiven.
        steamBalanceMb = t.contains("steamBalanceMb") ? t.getDouble("steamBalanceMb")
            : -Math.max(0, t.getDouble("steamRemainderMb"));
        if (!Double.isFinite(steamBalanceMb)) steamBalanceMb = 0;
        syncSteamPressure();
        overheatLatched = t.getBoolean("overheatLatched");
        coolantRemainderMilli = Math.max(0,Math.min(999,t.getInt("coolantRemainderMilli")));
        // Pre-1.0.6 saves stored installed upgrade levels; convert them
        // (plus any unpaid pending refund from an earlier 1.0.6 save)
        // into a one-time material refund, paid on the first server
        // tick. Clamped to the old max level 3 each; absent keys read
        // as 0, so old saves load without crashing.
        legacyRefundSpeed = Math.max(0,Math.min(3,t.getInt("speedUpgrades")))
            + Math.max(0,Math.min(3,t.getInt("legacyRefundSpeed")));
        legacyRefundEfficiency = Math.max(0,Math.min(3,t.getInt("efficiencyUpgrades")))
            + Math.max(0,Math.min(3,t.getInt("legacyRefundEfficiency")));
        legacyRefundCoolant = Math.max(0,Math.min(3,t.getInt("coolantUpgrades")))
            + Math.max(0,Math.min(3,t.getInt("legacyRefundCoolant")));
        progressTicks=Math.max(0,progressTicks);
        revalidateRequested = true;
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider p) {
        CompoundTag t = super.getUpdateTag(p);
        t.putInt("formedSize", formedSize);
        t.putInt("formedHeight", formedHeight);
        t.putInt("formedCoils", formedCoils);
        t.putInt("controllerLeft", controllerLeft);
        t.putInt("controllerDown", controllerDown);
        t.putInt("validationStage", validationStage.ordinal());
        t.putInt("missingCoils", missingCoils);
        t.putInt("matched", matched); t.putInt("total", total);
        for (ComponentKind k : ComponentKind.values())
            if (k.isPort()) t.putInt("ports_" + k.name(), portCount(k));
        t.putString("activeRecipe", activeRecipeId);
        t.putString("selectedRecipe", selectedRecipeId);
        t.putInt("progressTicks", progressTicks);
        t.putInt("detail", detail.ordinal());
        t.put("steamTank", steamTank.writeToNBT(p, new CompoundTag()));
        t.put("coolantTank", coolantTank.writeToNBT(p, new CompoundTag()));
        return t;
    }
}
