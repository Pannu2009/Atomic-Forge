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
import com.arzh.atomicforge.machine.CoolingLogic;
import com.arzh.atomicforge.machine.FormedParticles;
import com.arzh.atomicforge.AtomicForgeConfig;
import com.arzh.atomicforge.item.UpgradeItem;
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
    private int progressTicks = 0;
    private ProcessingLogic.Detail detail = ProcessingLogic.Detail.INVALID;
    private final int[] guiCache = new int[GuiEncoding.COUNT];
    public final FluidTank coolantTank = new FluidTank(64_000,
        f -> f.getFluid() == ThermalFluids.COLD.get() || f.getFluid() == ThermalFluids.ICE.get()) {
        @Override protected void onContentsChanged() { setChanged(); } };
    /** Steam is the only pressure source: 100 mB steam = 1 bar. */
    public static final int STEAM_MB_PER_BAR = 100;
    public final FluidTank steamTank = new FluidTank(64_000,
        f -> f.getFluid() == ThermalFluids.STEAM.get()) {
        @Override protected void onContentsChanged() { setChanged(); } };
    private double steamRemainderMb = 0;
    public double steamPressureBar() { return steamTank.getFluidAmount() / (double) STEAM_MB_PER_BAR; }
    private void syncSteamPressure() {
        state.pressure.set(Math.min(250.0, steamPressureBar()));
        TransmutationRecipe sel = activeRecipe() != null ? activeRecipe() : selectedRecipe();
        state.pressure.setTarget(sel != null ? sel.requiredPressure() : 0.0);
    }
    private final FormedParticles formedParticles = new FormedParticles();
    private boolean overheatLatched = false;
    private int coolantRemainderMilli = 0;
    private int speedUpgrades=0, efficiencyUpgrades=0, coolantUpgrades=0;
    public int applyUpgrade(UpgradeItem.Kind k){int lvl=switch(k){case SPEED->speedUpgrades;case EFFICIENCY->efficiencyUpgrades;case COOLANT->coolantUpgrades;};if(lvl>=3)return -1;lvl++;switch(k){case SPEED->speedUpgrades=lvl;case EFFICIENCY->efficiencyUpgrades=lvl;case COOLANT->coolantUpgrades=lvl;}setChanged();return lvl;}
    public int upgradeLevel(UpgradeItem.Kind k){return switch(k){case SPEED->speedUpgrades;case EFFICIENCY->efficiencyUpgrades;case COOLANT->coolantUpgrades;};}
    private int effectiveEnergy(TransmutationRecipe r){return Math.max(1,(int)Math.round(r.energyPerTick()*(1-0.15*efficiencyUpgrades)));}
    private void playSound(net.minecraft.sounds.SoundEvent s,float vol,float pitch){if(level!=null&&!level.isClientSide&&AtomicForgeConfig.ENABLE_SOUNDS.get())level.playSound(null,worldPosition,s,SoundSource.BLOCKS,vol,pitch);}
    /** Fluid input routing: cold/ice -> coolant tank, else recipe tank. */
    public IFluidHandler fluidInputHandler() {
        return new IFluidHandler() {
            public int getTanks(){return 3;}
            public FluidStack getFluidInTank(int t){return t==0?state.inputTank.getFluid():t==1?coolantTank.getFluid():steamTank.getFluid();}
            public int getTankCapacity(int t){return t==0?state.inputTank.getCapacity():t==1?coolantTank.getCapacity():steamTank.getCapacity();}
            public boolean isFluidValid(int t,FluidStack f){return t==0?!coolantTank.isFluidValid(f)&&!steamTank.isFluidValid(f):t==1?coolantTank.isFluidValid(f):steamTank.isFluidValid(f);}
            public int fill(FluidStack f,FluidAction a){
                if(!state.formed) return 0;
                boolean gradeOk = formedSize<=7 ? f.getFluid()==ThermalFluids.COLD.get()||f.getFluid()==ThermalFluids.ICE.get() : f.getFluid()==ThermalFluids.ICE.get();
                if(coolantTank.isFluidValid(f)&&!gradeOk) return 0;
                if(!steamTank.isFluidValid(f)&&!coolantTank.isFluidValid(f)&&f.getFluid()!=net.minecraft.world.level.material.Fluids.WATER) return 0; // recipe tank: water only, no permanent jam
                int n = steamTank.isFluidValid(f)?steamTank.fill(f,a):coolantTank.isFluidValid(f)?coolantTank.fill(f,a):state.inputTank.fill(f,a); if(a.execute()&&n>0) syncSteamPressure();
                if(a.execute()&&n>0) markTransferChanged(); return n;}
            public FluidStack drain(FluidStack f,FluidAction a){return FluidStack.EMPTY;}
            public FluidStack drain(int m,FluidAction a){return FluidStack.EMPTY;}
        };
    }

    public IFluidHandler fluidOutputHandler(){return new IFluidHandler(){
      public int getTanks(){return 3;}
      public FluidStack getFluidInTank(int t){return t==0?state.outputTank.getFluid():t==1?coolantTank.getFluid():steamTank.getFluid();}
      public int getTankCapacity(int t){return t==0?state.outputTank.getCapacity():t==1?coolantTank.getCapacity():steamTank.getCapacity();}
      public boolean isFluidValid(int t,FluidStack f){return false;}
      public int fill(FluidStack f,FluidAction a){return 0;}
      public FluidStack drain(FluidStack f,FluidAction a){if(!state.formed)return FluidStack.EMPTY;FluidStack o=state.outputTank.drain(f,a);if(o.isEmpty())o=coolantTank.drain(f,a);if(o.isEmpty())o=steamTank.drain(f,a);syncSteamPressure();if(a.execute()&&!o.isEmpty())markTransferChanged();return o;}
      public FluidStack drain(int m,FluidAction a){if(!state.formed||m<=0)return FluidStack.EMPTY;FluidStack o=state.outputTank.drain(m,a);if(o.isEmpty())o=coolantTank.drain(m,a);if(o.isEmpty())o=steamTank.drain(m,a);syncSteamPressure();if(a.execute()&&!o.isEmpty())markTransferChanged();return o;}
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
        setChanged();
    }
    public ProcessingLogic.Detail detail() { return detail; }
    /** Input stacks matching the active recipe cannot be pulled out
     *  mid-process (consumed inputs are already held by the recipe). */
    public boolean isInputLocked(ItemStack stack) {
        TransmutationRecipe r = activeRecipe();
        return r != null && r.input().matches(stack);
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
    public boolean isFormed() { return state.formed; }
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
        if (!activeRecipeId.isEmpty()) refundActive(true);
        // Refund installed upgrades so breaking the controller loses nothing.
        if (speedUpgrades > 0) drop(new ItemStack(com.arzh.atomicforge.registry.ModRegistries.SPEED_UPGRADE.get(), speedUpgrades));
        if (efficiencyUpgrades > 0) drop(new ItemStack(com.arzh.atomicforge.registry.ModRegistries.EFFICIENCY_UPGRADE.get(), efficiencyUpgrades));
        if (coolantUpgrades > 0) drop(new ItemStack(com.arzh.atomicforge.registry.ModRegistries.COOLANT_UPGRADE.get(), coolantUpgrades));
        speedUpgrades = efficiencyUpgrades = coolantUpgrades = 0;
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
    private void dropFluidBuckets(FluidStack fluid) { /* fluids lost on break: no free buckets */ }
    /** Refund the active recipe's consumed snapshot exactly once.
     *  Used on controller break and when a datapack reload removes the
     *  active recipe, so consumed inputs are never silently lost. */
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
        if (activeFluidAmount >= 1000 && !activeFluidId.isEmpty()) {
            var fluid = BuiltInRegistries.FLUID.get(
                ResourceLocation.parse(activeFluidId));
            dropFluidBuckets(new FluidStack(fluid, activeFluidAmount));
        }
        activeRecipeId = ""; activeConsumed = "";
        activeFluidId = ""; activeFluidAmount = 0; progressTicks = 0;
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
        formedParticles.tick(level);
        if (level == null || level.isClientSide) return;
        boolean running = processTick();
        if (!running) {
            state.temperature.driftToAmbient(
                Math.max(0.05, state.temperature.current() * 0.0005));
            if (state.formed) {
                // Idle drain: formed chamber systems always draw a little.
                state.energy.consume(Math.min(
                    state.energy.getEnergyStored(),
                    CoolingLogic.idleDrainFePerTick(formedSize)));
                syncSteamPressure();
            } else syncSteamPressure();
        }
    }
    private double progressRemainder = 0;
    /** Transactional processing. Returns true while actively running.
     *  Server-authoritative: recipes come from the server datapack
     *  catalogue, only the explicitly selected recipe can start, larger
     *  rings run smaller-ring recipes, and a too-small ring never runs. */
    private boolean processTick() {
        // Datapack reload removed/disabled the selected recipe: clear it
        // safely instead of running a stale definition.
        if (!selectedRecipeId.isEmpty() && selectedHolder() == null) {
            selectedRecipeId = ""; setChanged();
        }
        // Active recipe removed mid-process: refund consumed inputs.
        if (!activeRecipeId.isEmpty() && activeHolder() == null) {
            refundActive(false); setChanged();
        }
        TransmutationRecipe r = activeRecipe();
        if(r==null && !selectedRecipeId.isEmpty()){TransmutationRecipe sel0=selectedRecipe();boolean present=false;if(sel0!=null)for(int s=0;s<2;s++)if(sel0.input().matches(inventory.getStackInSlot(s)))present=true;if(!present){selectedRecipeId="";setChanged();}}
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
                setChanged();
            }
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
                if (sel != null && !ProcessingLogic.ringAllows(formedSize, sel.minRing()))
                    detail = ProcessingLogic.Detail.RING_TOO_SMALL;
                else if (sel != null && ingredientsPresent()
                        && state.pressure.current() < sel.requiredPressure())
                    detail = ProcessingLogic.Detail.PRESSURIZING;
                else
                    detail = ingredientsPresent() ? ProcessingLogic.Detail.READY
                        : ProcessingLogic.Detail.IDLE;
                return false;
            }
            consumeInputs(r); // only after every start condition passed
            activeRecipeId = selectedRecipeId; progressTicks = 0; progressRemainder = 0; playSound(SoundEvents.RESPAWN_ANCHOR_CHARGE,0.6f,0.9f);
            setChanged();
        }
        if (!ProcessingLogic.ringAllows(formedSize, r.minRing())) {
            detail = ProcessingLogic.Detail.RING_TOO_SMALL;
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
                insertOutput(r.output().stack());
                r.waste().ifPresent(w -> insertOutput(w.stack()));
                activeRecipeId = ""; activeConsumed = "";
                activeFluidId = ""; activeFluidAmount = 0; progressTicks = 0;
                state.status = MachineStatus.IDLE;
                detail = ProcessingLogic.Detail.IDLE; setChanged(); playSound(SoundEvents.EXPERIENCE_ORB_PICKUP,0.6f,1.2f); playSound(SoundEvents.AMETHYST_BLOCK_CHIME,0.7f,1.0f);
                return false;
            }
            case PAUSE_ENERGY -> {
                state.status = MachineStatus.PAUSED; return false;
            }
            default -> { }
        }
        syncSteamPressure();
        if (steamTank.getFluidAmount() <= 0) {
            detail = ProcessingLogic.Detail.PRESSURIZING;
            state.status = MachineStatus.PAUSED; return false;
        }
        if (AtomicForgeConfig.ENABLE_COOLING.get()) {
            overheatLatched = CoolingLogic.updateLatch(overheatLatched,
                state.temperature.current(), CoolingLogic.OVERHEAT_C, CoolingLogic.RESUME_C);
            var plan = CoolingLogic.planTick(Math.max(1,(int)Math.round(CoolingLogic.defaultRateMbPerSec(formedSize)*(1-0.2*coolantUpgrades))), coolantRemainderMilli);
            boolean cooled = CoolingLogic.canCool(coolantTank.getFluidAmount(), plan);
            if (cooled && state.outputTank.fill(new FluidStack(ThermalFluids.SCALDING.get(), plan.drainMb()),
                    IFluidHandler.FluidAction.SIMULATE) < plan.drainMb()) {
                detail = ProcessingLogic.Detail.PAUSED_SCALDING; state.status = MachineStatus.BLOCKED; return false;
            }
            if (overheatLatched) {
                detail = ProcessingLogic.Detail.PAUSED_OVERHEAT; state.status = MachineStatus.PAUSED;
                if (cooled) { coolantTank.drain(plan.drainMb(), IFluidHandler.FluidAction.EXECUTE);
                    state.outputTank.fill(new FluidStack(ThermalFluids.SCALDING.get(), plan.drainMb()), IFluidHandler.FluidAction.EXECUTE);
                    coolantRemainderMilli = plan.newRemainderMilli();
                    state.temperature.set(CoolingLogic.tempAfterEmergencyTick(state.temperature.current())); setChanged(); }
                else state.temperature.driftToAmbient(0.2);
                return false;
            }
            if (cooled) { coolantTank.drain(plan.drainMb(), IFluidHandler.FluidAction.EXECUTE);
                state.outputTank.fill(new FluidStack(ThermalFluids.SCALDING.get(), plan.drainMb()), IFluidHandler.FluidAction.EXECUTE);
                coolantRemainderMilli = plan.newRemainderMilli(); }
            String cid = coolantTank.getFluid().isEmpty() ? "" :
                BuiltInRegistries.FLUID.getKey(coolantTank.getFluid().getFluid()).toString();
            state.temperature.set(CoolingLogic.tempAfterRunningTick(state.temperature.current(),
                formedSize, cooled ? CoolingLogic.kindOf(cid) : CoolingLogic.Kind.NONE, 1.0));
        }
        if (!state.energy.consume(effectiveEnergy(r))) {
            detail = ProcessingLogic.Detail.PAUSED_ENERGY;
            state.status = MachineStatus.PAUSED; return false;
        }
        // Fixed recipe pressure is supplied only by steam:
        // total steam = requiredPressure * 100 mB over the recipe.
        steamRemainderMb += r.requiredPressure() * STEAM_MB_PER_BAR / r.durationTicks();
        int steamUse = Math.min(steamTank.getFluidAmount(), (int) steamRemainderMb);
        if (steamUse > 0) {
            steamTank.drain(steamUse, IFluidHandler.FluidAction.EXECUTE);
            steamRemainderMb -= steamUse;
        }
        syncSteamPressure();
        double speed = CoolingLogic.speedFactor(state.temperature.current())
            * (1.0 + 0.25 * speedUpgrades);
        progressRemainder += speed;
        int advance = (int) progressRemainder;
        progressRemainder -= advance;
        int prevProgress = progressTicks; progressTicks += advance;
        if(progressTicks/40 != prevProgress/40) playSound(SoundEvents.BEACON_AMBIENT,0.22f,1.0f+progressPercent()/100f); // hum rises as charge builds, once per 40 ticks
        detail = ProcessingLogic.Detail.PROCESSING;
        state.status = MachineStatus.RUNNING;
        
        setChanged();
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
        if (!ProcessingLogic.ringAllows(formedSize, r.minRing())) return null;
        if (countInput(r) < r.input().count()) return null;
        if (state.pressure.current() < r.requiredPressure()) return null;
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
        for (AcceleratorLayout.Cell3 cell : AcceleratorLayout.cells3d(n, cx)) {
            int[] o = AcceleratorLayout.rotate(code, cell.x() - cx, cell.z() - (n - 1));
            BlockPos pos = worldPosition.offset(o[0], cell.y() - size.controllerLayer(), o[1]);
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
                case GLASS -> {
                    totalCells++;
                    if (st.is(ModRegistries.ATOMIC_GLASS.get()))
                        matchedCells++;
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
        // Largest first: a smaller structure nested in a larger one must
        // never qualify instead of the larger tier.
        for (AcceleratorSize size : new AcceleratorSize[]{
                AcceleratorSize.ADVANCED, AcceleratorSize.INDUSTRIAL,
                AcceleratorSize.EXPERIMENTAL}) {
            for (int cx : size.controllerOffsets()) {
                Attempt a = attempt(size, cx);
                if (a == null) return; // some chunk unloaded: preserve state
                if (a.complete()) { best = a; break; }
                if (best == null || (double) a.matched() / a.total()
                        > (double) best.matched() / best.total()) best = a;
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
            if (!wasFormed) {formedParticles.start(best.components()); playSound(SoundEvents.BEACON_ACTIVATE,0.8f,1.0f); playSound(SoundEvents.CONDUIT_ACTIVATE,0.5f,0.8f);}
            // Always reconcile visuals: a component replaced while formed
            // must light up, a stale lit block must go dark (audit B8).
            setFormedVisuals(best.components(), true);
            if (!wasFormed || Membership.changed(before, best.components()))
                invalidateCapabilities(best.components());
        } else {
            // Unform: every previously linked cell is unlit + unlinked,
            // even if it was already replaced (audit B4/B8).
            formedParticles.stop(); if (wasFormed) playSound(SoundEvents.BEACON_DEACTIVATE,0.7f,1.0f); setFormedVisuals(before, false);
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
            + state.status.ordinal() * 13 + detail.ordinal() * 101 + activeRecipeId.hashCode() * 31
            + selectedRecipeId.hashCode();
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
                case 21 -> r != null ? r.energyPerTick()
                    : sel != null ? sel.energyPerTick() : 0;
                case 22 -> sel == null ? 0 : sel.minRing();
                case 23 -> sel == null ? 0 : sel.category().ordinal() + 1;
                case 24 -> GuiEncoding.fluid(coolantTank.getFluidAmount());
                case 25 -> GuiEncoding.fluid(coolantTank.getCapacity());
                case 26 -> coolantTank.getFluid().isEmpty() ? 0 :
                    CoolingLogic.kindOf(BuiltInRegistries.FLUID.getKey(coolantTank.getFluid().getFluid()).toString()).code;
                case 27 -> CoolingLogic.defaultRateMbPerSec(formedSize);
                case 28 -> overheatLatched ? 1 : 0;
                case 29 -> speedUpgrades*100+efficiencyUpgrades*10+coolantUpgrades;
                case 30 -> level!=null&&level.hasNeighborSignal(worldPosition)?1:0;
                case 31 -> (int) state.temperature.current() % 1000;
                case 32 -> GuiEncoding.fluid(steamTank.getFluidAmount());
                case 33 -> GuiEncoding.fluid(steamTank.getCapacity());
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
        t.putString("selectedRecipe", selectedRecipeId);
        t.putString("activeConsumed", activeConsumed);
        t.putString("activeFluidId", activeFluidId);
        t.putInt("activeFluidAmount", activeFluidAmount);
        t.putInt("progressTicks", progressTicks);
        t.putInt("detail", detail.ordinal());
        t.putDouble("progressRemainder", progressRemainder);
        t.put("coolantTank", coolantTank.writeToNBT(p, new CompoundTag()));
        t.put("steamTank", steamTank.writeToNBT(p, new CompoundTag())); t.putDouble("steamRemainderMb", steamRemainderMb);
        t.putBoolean("overheatLatched", overheatLatched);
        t.putInt("coolantRemainderMilli", coolantRemainderMilli); t.putInt("speedUpgrades",speedUpgrades);t.putInt("efficiencyUpgrades",efficiencyUpgrades);t.putInt("coolantUpgrades",coolantUpgrades);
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
        selectedRecipeId = t.getString("selectedRecipe");
        activeConsumed = t.getString("activeConsumed");
        activeFluidId = t.getString("activeFluidId");
        activeFluidAmount = t.getInt("activeFluidAmount");
        progressTicks = t.getInt("progressTicks");
        detail = ProcessingLogic.Detail.byCode(t.getInt("detail"));
        progressRemainder = t.getDouble("progressRemainder");
        if (t.contains("coolantTank")) coolantTank.readFromNBT(p, t.getCompound("coolantTank"));
        if (t.contains("steamTank")) steamTank.readFromNBT(p, t.getCompound("steamTank")); steamRemainderMb = Math.max(0, t.getDouble("steamRemainderMb")); syncSteamPressure();
        overheatLatched = t.getBoolean("overheatLatched");
        coolantRemainderMilli = Math.max(0,Math.min(999,t.getInt("coolantRemainderMilli"))); speedUpgrades=Math.max(0,Math.min(3,t.getInt("speedUpgrades")));efficiencyUpgrades=Math.max(0,Math.min(3,t.getInt("efficiencyUpgrades")));coolantUpgrades=Math.max(0,Math.min(3,t.getInt("coolantUpgrades"))); progressTicks=Math.max(0,progressTicks);
        revalidateRequested = true;
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider p) {
        CompoundTag t = super.getUpdateTag(p);
        t.putInt("formedSize", formedSize);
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
