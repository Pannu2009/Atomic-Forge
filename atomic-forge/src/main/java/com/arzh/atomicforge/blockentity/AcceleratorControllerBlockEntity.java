package com.arzh.atomicforge.blockentity;
import com.arzh.atomicforge.block.AcceleratorComponentBlock;
import com.arzh.atomicforge.block.AcceleratorControllerBlock;
import com.arzh.atomicforge.menu.AcceleratorMenu;
import com.arzh.atomicforge.multiblock.AcceleratorLayout;
import com.arzh.atomicforge.multiblock.AcceleratorMultiblock;
import com.arzh.atomicforge.multiblock.AcceleratorSize;
import com.arzh.atomicforge.multiblock.ComponentKind;
import com.arzh.atomicforge.machine.GuiEncoding;
import com.arzh.atomicforge.machine.Membership;
import com.arzh.atomicforge.machine.PortCounter;
import com.arzh.atomicforge.machine.ProcessingLogic;
import com.arzh.atomicforge.recipe.AcceleratorRecipe;
import com.arzh.atomicforge.registry.ModRegistries;
import com.arzh.atomiccore.api.MachineStatus;
import com.arzh.atomiccore.machine.AbstractMachineBlockEntity;
import com.arzh.atomiccore.machine.MachineState;
import com.arzh.atomiccore.multiblock.MultiblockDefinition;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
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
    private int formedSize = 0;
    private int matched = 0, total = 0;
    private final Map<ComponentKind, Integer> portCounts = new EnumMap<>(ComponentKind.class);
    private boolean revalidateRequested = true;
    private List<BlockPos> linkedCells = List.of();
    private int lastExtraHash = Integer.MIN_VALUE;
    private int lastImportantHash = Integer.MIN_VALUE;
    private long lastPacketTick = -100;
    private boolean contentsDropped = false;
    // Processing (Phase 3, 7x7 only). Inputs are consumed once at start;
    // activeRecipeId + elapsed persist in NBT so pause/unload/reload can
    // neither lose inputs nor generate outputs twice.
    private String activeRecipeId = "";
    private int progressTicks = 0;
    private ProcessingLogic.Detail detail = ProcessingLogic.Detail.INVALID;
    private final int[] guiCache = new int[GuiEncoding.COUNT];

    public AcceleratorControllerBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistries.CONTROLLER_BE.get(), pos, state,
            new MachineState(4_000_000, 64_000, 250.0, 1200.0), 4);
        // Phase 3 recipes use water in / water condensate out only.
        this.state.inputTank.setValidator(s -> s.getFluid() == Fluids.WATER);
        this.state.outputTank.setValidator(s -> s.getFluid() == Fluids.WATER);
    }
    public AcceleratorRecipe activeRecipe() {
        return activeRecipeId.isEmpty() ? null : AcceleratorRecipe.byId(activeRecipeId);
    }
    public ProcessingLogic.Detail detail() { return detail; }
    /** Input stacks matching the active recipe cannot be pulled out
     *  mid-process (consumed inputs are already held by the recipe). */
    public boolean isInputLocked(ItemStack stack) {
        AcceleratorRecipe r = activeRecipe();
        return r != null && !stack.isEmpty()
            && BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()
                .equals(r.inputItem());
    }
    public int progressPercent() {
        AcceleratorRecipe r = activeRecipe();
        return r == null ? 0 : Math.min(100, progressTicks * 100 / r.durationTicks());
    }
    @Override public MultiblockDefinition definition() {
        for (AcceleratorSize s : AcceleratorSize.values())
            if (s.size() == formedSize) return AcceleratorMultiblock.definition(s);
        return AcceleratorMultiblock.definition(AcceleratorSize.EXPERIMENTAL);
    }
    public int formedSize() { return formedSize; }
    public int portCount(ComponentKind kind) { return portCounts.getOrDefault(kind, 0); }
    public void requestRevalidate() { revalidateRequested = true; }
    /** A pipe/port transfer changed shared state: mark dirty so it saves
     *  (audit B5). Sync packets stay throttled in syncIfChanged (B9). */
    public void markTransferChanged() { setChanged(); }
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
        AcceleratorRecipe r = activeRecipe();
        if (r != null) {
            drop(new ItemStack(item(r.inputItem()), r.inputCount()));
            dropWaterBuckets(r.fluidInAmount());
            activeRecipeId = ""; progressTicks = 0;
        }
        dropWaterBuckets(state.inputTank.getFluidAmount());
        dropWaterBuckets(state.outputTank.getFluidAmount());
        state.inputTank.setFluid(net.neoforged.neoforge.fluids.FluidStack.EMPTY);
        state.outputTank.setFluid(net.neoforged.neoforge.fluids.FluidStack.EMPTY);
        List<BlockPos> cells = linkedCells;
        setFormedVisuals(cells, false);
        unlinkAll(cells);
        invalidateCapabilities(cells);
        linkedCells = List.of();
        portCounts.clear();
        formedSize = 0;
        state.formed = false;
        state.status = MachineStatus.UNFORMED;
        setChanged();
    }
    private void drop(ItemStack stack) {
        if (!stack.isEmpty())
            Containers.dropItemStack(level, worldPosition.getX() + 0.5,
                worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, stack);
    }
    private void dropWaterBuckets(int mb) {
        for (int i = 0; i < mb / 1000; i++) drop(new ItemStack(Items.WATER_BUCKET));
    }
    /** Force pipes to re-query capabilities after formation/link changes
     *  instead of keeping a stale cached handler (audit B1). */
    private void invalidateCapabilities(List<BlockPos> cells) {
        if (level == null || level.isClientSide) return;
        level.invalidateCapabilities(worldPosition);
        for (BlockPos pos : cells) level.invalidateCapabilities(pos);
    }
    @Override protected void machineTick() {
        if (revalidateRequested) { revalidateRequested = false; revalidate(); }
        if (level == null || level.isClientSide) return;
        boolean running = processTick();
        if (!running) state.temperature.driftToAmbient(0.05);
        if (!state.formed) state.pressure.remove(0.1);
    }
    /** Transactional processing. Returns true while actively running. */
    private boolean processTick() {
        AcceleratorRecipe r = activeRecipe();
        if (!state.formed || formedSize != 7) {
            // Pause safely: progress + consumed inputs are kept, never lost.
            detail = ProcessingLogic.Detail.INVALID;
            if (r != null) state.status = MachineStatus.PAUSED;
            return false;
        }
        if (r == null) {
            r = findStartableRecipe();
            if (r == null) {
                state.status = MachineStatus.IDLE;
                detail = ingredientsPresent() ? ProcessingLogic.Detail.READY
                    : ProcessingLogic.Detail.IDLE;
                return false;
            }
            consumeInputs(r); // only after every start condition passed
            activeRecipeId = r.id(); progressTicks = 0;
            setChanged();
        }
        ProcessingLogic.Decision decision = ProcessingLogic.decide(true,
            progressTicks, r.durationTicks(), state.energy.getEnergyStored(),
            r.energyPerTick(), outputFits(r) && fluidOutputFits(r));
        detail = ProcessingLogic.detail(decision, true);
        switch (decision) {
            case PAUSE_OUTPUT -> {
                // Output full: pause, generate nothing, lose nothing.
                state.status = MachineStatus.BLOCKED; return false;
            }
            case COMPLETE -> {
                insertOutput(r);
                if (r.fluidOutAmount() > 0)
                    state.outputTank.fill(
                        new FluidStack(Fluids.WATER, r.fluidOutAmount()),
                        IFluidHandler.FluidAction.EXECUTE);
                activeRecipeId = ""; progressTicks = 0;
                state.status = MachineStatus.IDLE;
                detail = ProcessingLogic.Detail.IDLE; setChanged();
                return false;
            }
            case PAUSE_ENERGY -> {
                // Insufficient energy: progress + inputs preserved, resumes
                // automatically when power returns.
                state.status = MachineStatus.PAUSED; return false;
            }
            default -> { }
        }
        if (!state.energy.consume(r.energyPerTick())) {
            detail = ProcessingLogic.Detail.PAUSED_ENERGY;
            state.status = MachineStatus.PAUSED; return false;
        }
        progressTicks++;
        detail = ProcessingLogic.Detail.PROCESSING;
        state.status = MachineStatus.RUNNING;
        state.temperature.heat(0.02);
        setChanged();
        return true;
    }
    private boolean ingredientsPresent() {
        for (AcceleratorRecipe r : AcceleratorRecipe.ALL)
            if (formedSize >= r.requiredSize()
                    && countInput(item(r.inputItem())) >= r.inputCount())
                return true;
        return false;
    }
    private Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }
    private int countInput(Item item) {
        int n = 0;
        for (int s = 0; s < 2; s++) {
            ItemStack st = inventory.getStackInSlot(s);
            if (st.is(item)) n += st.getCount();
        }
        return n;
    }
    private boolean outputFits(AcceleratorRecipe r) {
        String[] items = new String[2]; int[] counts = new int[2];
        for (int s = 0; s < 2; s++) {
            ItemStack st = inventory.getStackInSlot(2 + s);
            items[s] = st.isEmpty() ? "" :
                BuiltInRegistries.ITEM.getKey(st.getItem()).toString();
            counts[s] = st.getCount();
        }
        return AcceleratorRecipe.outputFits(items, counts, 64,
            r.outputItem(), r.outputCount());
    }
    private boolean fluidOutputFits(AcceleratorRecipe r) {
        return r.fluidOutAmount() == 0 || state.outputTank.fill(
            new FluidStack(Fluids.WATER, r.fluidOutAmount()),
            IFluidHandler.FluidAction.SIMULATE) == r.fluidOutAmount();
    }
    private AcceleratorRecipe findStartableRecipe() {
        for (AcceleratorRecipe r : AcceleratorRecipe.ALL) {
            if (formedSize < r.requiredSize()) continue;
            if (countInput(item(r.inputItem())) < r.inputCount()) continue;
            if (state.energy.getEnergyStored() < r.energyPerTick()) continue;
            if (r.fluidInAmount() > 0 && (state.inputTank.getFluidAmount() < r.fluidInAmount()
                    || state.inputTank.getFluid().getFluid() != Fluids.WATER)) continue;
            if (!outputFits(r) || !fluidOutputFits(r)) continue;
            return r;
        }
        return null;
    }
    private void consumeInputs(AcceleratorRecipe r) {
        int remaining = r.inputCount(); Item item = item(r.inputItem());
        for (int s = 0; s < 2 && remaining > 0; s++) {
            ItemStack st = inventory.getStackInSlot(s);
            if (!st.is(item)) continue;
            int take = Math.min(remaining, st.getCount());
            st.shrink(take); remaining -= take;
            if (st.isEmpty()) inventory.setStackInSlot(s, ItemStack.EMPTY);
        }
        if (r.fluidInAmount() > 0)
            state.inputTank.drain(r.fluidInAmount(), IFluidHandler.FluidAction.EXECUTE);
    }
    private void insertOutput(AcceleratorRecipe r) {
        int remaining = r.outputCount(); Item item = item(r.outputItem());
        for (int s = 2; s < 4 && remaining > 0; s++) {
            ItemStack st = inventory.getStackInSlot(s);
            if (st.isEmpty()) {
                int put = Math.min(remaining, 64);
                inventory.setStackInSlot(s, new ItemStack(item, put));
                remaining -= put;
            } else if (st.is(item)) {
                int put = Math.min(remaining, 64 - st.getCount());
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
    private record Attempt(AcceleratorSize size, int controllerX, int matched,
                           int total, boolean complete, boolean conflict,
                           List<BlockPos> components,
                           Map<ComponentKind, Integer> ports) {}
    private Attempt attempt(AcceleratorSize size, int cx) {
        int n = size.size(), code = facingCode();
        int matchedCells = 0, totalCells = 0;
        boolean conflict = false;
        List<BlockPos> components = new ArrayList<>();
        List<ComponentKind> kinds = new ArrayList<>();
        for (AcceleratorLayout.Cell cell : AcceleratorLayout.cells(n, cx)) {
            int[] o = AcceleratorLayout.rotate(code, cell.x() - cx, cell.z() - (n - 1));
            BlockPos pos = worldPosition.offset(o[0], 0, o[1]);
            if (!level.hasChunkAt(pos)) return null; // unloaded: keep prior state
            BlockState st = level.getBlockState(pos);
            switch (cell.kind()) {
                case CONTROLLER -> { totalCells++; if (pos.equals(worldPosition)) matchedCells++; }
                case FRAME -> {
                    totalCells++;
                    if (st.is(ModRegistries.STRUCTURAL_FRAME.get())) {
                        matchedCells++; components.add(pos);
                        conflict |= claimedByOther(pos);
                    }
                }
                case COIL_OR_PORT -> {
                    totalCells++;
                    if (ModRegistries.isCoilOrPort(st)) {
                        matchedCells++; components.add(pos);
                        conflict |= claimedByOther(pos);
                        if (st.getBlock() instanceof AcceleratorComponentBlock b)
                            kinds.add(b.kind());
                    }
                }
                case INTERIOR -> {
                    totalCells++;
                    if (st.isAir() || st.canBeReplaced()) matchedCells++;
                }
            }
        }
        return new Attempt(size, cx, matchedCells, totalCells,
            matchedCells == totalCells && !conflict, conflict, components, PortCounter.count(kinds));
    }
    private boolean claimedByOther(BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof AcceleratorComponentBlockEntity be
                && be.controllerPos != null && !be.controllerPos.equals(worldPosition)) {
            AcceleratorControllerBlockEntity other = be.linkedController();
            // A real claim: other controller formed AND this cell is in
            // its membership. Anything else is an orphan link (controller
            // broken, unformed, or membership moved on) — clear it so the
            // component can be claimed again (audit B4).
            if (other != null && other.state.formed
                    && other.linkedCells.contains(pos)) return true;
            be.unlink(be.controllerPos);
            level.invalidateCapabilities(pos);
        }
        return false;
    }
    @Override public void revalidate() {
        if (level == null || level.isClientSide) return;
        Attempt best = null;
        for (AcceleratorSize size : AcceleratorSize.values()) {
            for (int cx : size.controllerOffsets()) {
                Attempt a = attempt(size, cx);
                if (a == null) return; // some chunk unloaded: preserve state
                if (a.complete()) { best = a; break; }
                if (best == null || a.matched() > best.matched()) best = a;
            }
            if (best != null && best.complete()) break;
        }
        if (best == null) return;
        boolean wasFormed = state.formed;
        List<BlockPos> before = linkedCells;
        matched = best.matched(); total = best.total();
        portCounts.clear();
        if (best.complete()) portCounts.putAll(best.ports());
        if (best.complete()) {
            formedSize = best.size().size();
            state.formed = true;
            if (activeRecipe() == null) state.status = MachineStatus.IDLE;
            // Orphans: cells linked before that are no longer members
            // get unlinked, unlit and capability-invalidated (B4/B8/B1).
            List<BlockPos> orphans = Membership.orphans(before, best.components());
            if (!orphans.isEmpty()) {
                setFormedVisuals(orphans, false);
                unlinkAll(orphans);
                invalidateCapabilities(orphans);
            }
            linkAll(best.components());
            // Always reconcile visuals: a component replaced while formed
            // must light up, a stale lit block must go dark (audit B8).
            setFormedVisuals(best.components(), true);
            if (!wasFormed || Membership.changed(before, best.components()))
                invalidateCapabilities(best.components());
        } else {
            // Unform: every previously linked cell is unlit + unlinked,
            // even if it was already replaced (audit B4/B8).
            setFormedVisuals(before, false);
            unlinkAll(before);
            if (wasFormed || !before.isEmpty()) invalidateCapabilities(before);
            formedSize = 0;
            state.formed = false;
            state.status = best.conflict() ? MachineStatus.ERROR : MachineStatus.UNFORMED;
            linkedCells = List.of();
        }
        setChanged();
    }
    private void linkAll(List<BlockPos> cells) {
        linkedCells = List.copyOf(cells);
        for (BlockPos pos : cells)
            if (level.getBlockEntity(pos) instanceof AcceleratorComponentBlockEntity be)
                be.link(worldPosition);
    }
    private void unlinkAll(List<BlockPos> cells) {
        for (BlockPos pos : cells)
            if (level != null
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
        int important = formedSize * 31 + (state.formed ? 1 : 0) * 7
            + state.status.ordinal() * 13 + activeRecipeId.hashCode();
        for (ComponentKind k : ComponentKind.values())
            if (k.isPort()) important = important * 31 + portCount(k);
        int h = important * 31 + matched * 7 + total
            + progressPercent() * 17
            + state.energy.getEnergyStored() / 1000
            + state.inputTank.getFluidAmount() / 100
            + state.outputTank.getFluidAmount() / 100
            + (int) state.temperature.current()
            + (int) (state.pressure.current() * 10);
        boolean structural = important != lastImportantHash;
        if (h == lastExtraHash && !structural) return;
        if (!structural && tickCount - lastPacketTick < 10) return;
        lastImportantHash = important;
        lastExtraHash = h;
        lastPacketTick = tickCount;
        setChanged();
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
            AcceleratorRecipe r = activeRecipe();
            return switch (i) {
                case 0 -> GuiEncoding.energyHigh(state.energy.getEnergyStored());
                case 1 -> GuiEncoding.energyHigh(state.energy.getMaxEnergyStored());
                case 2 -> (int) (state.pressure.current() * 10);
                case 3 -> (int) (state.temperature.current() * 10);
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
                case 17 -> r == null ? 0 : AcceleratorRecipe.ALL.indexOf(r) + 1;
                case 18 -> GuiEncoding.fluid(state.outputTank.getCapacity());
                case 19 -> GuiEncoding.energyLow(state.energy.getEnergyStored());
                case 20 -> detail.ordinal();
                case 21 -> r == null ? 0 : r.energyPerTick();
                default -> 0;
            };
        }
        public void set(int i, int v) {
            if (i >= 0 && i < guiCache.length) guiCache[i] = v;
        }
        public int getCount() { return GuiEncoding.COUNT; }
    };
    public void openGui(Player player) {
        if (player instanceof ServerPlayer sp)
            sp.openMenu(this, buf -> buf.writeBlockPos(worldPosition));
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
        t.putInt("matched", matched); t.putInt("total", total);
        for (ComponentKind k : ComponentKind.values())
            if (k.isPort()) t.putInt("ports_" + k.name(), portCount(k));
        long[] cells = linkedCells.stream().mapToLong(BlockPos::asLong).toArray();
        t.putLongArray("linkedCells", cells);
        t.putString("activeRecipe", activeRecipeId);
        t.putInt("progressTicks", progressTicks);
    }
    @Override protected void loadAdditional(CompoundTag t, HolderLookup.Provider p) {
        super.loadAdditional(t, p);
        formedSize = t.getInt("formedSize");
        matched = t.getInt("matched"); total = t.getInt("total");
        portCounts.clear();
        for (ComponentKind k : ComponentKind.values())
            if (k.isPort()) portCounts.put(k, t.getInt("ports_" + k.name()));
        List<BlockPos> cells = new ArrayList<>();
        for (long v : t.getLongArray("linkedCells")) cells.add(BlockPos.of(v));
        linkedCells = List.copyOf(cells);
        activeRecipeId = t.getString("activeRecipe");
        progressTicks = t.getInt("progressTicks");
        revalidateRequested = true;
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider p) {
        CompoundTag t = super.getUpdateTag(p);
        t.putInt("formedSize", formedSize);
        t.putInt("matched", matched); t.putInt("total", total);
        for (ComponentKind k : ComponentKind.values())
            if (k.isPort()) t.putInt("ports_" + k.name(), portCount(k));
        t.putString("activeRecipe", activeRecipeId);
        t.putInt("progressTicks", progressTicks);
        return t;
    }
}
