package com.arzh.atomicforge.blockentity;
import com.arzh.atomiccore.api.TemperatureState;
import com.arzh.atomiccore.machine.AtomicEnergyStorage;
import com.arzh.atomicforge.machine.GuiEncoding;
import com.arzh.atomicforge.machine.MachineKind;
import com.arzh.atomicforge.machine.Phase7Fluids;
import com.arzh.atomicforge.machine.Phase7Logic;
import com.arzh.atomicforge.menu.SimpleMachineMenu;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;
/**
 * Shared base for Phase 7 single-block machines. Not an
 * AbstractMachineBlockEntity: that base is for multiblock
 * controllers (definition()/formed). These machines own a small
 * energy buffer, up to three tanks (in/aux/out, see MachineKind),
 * a 2-slot inventory (0 input, 1 output) and a temperature.
 * Server authoritative; GUI values sync through ContainerData
 * (short-safe via GuiEncoding), fluid identities through the
 * update tag. Subclasses only write machineTick().
 */
public abstract class SimpleMachineBlockEntity extends BlockEntity
        implements MenuProvider {
    public static final int SLOT_IN = 0, SLOT_OUT = 1;
    public final MachineKind kind;
    public final AtomicEnergyStorage energy;
    public final FluidTank tankIn, tankAux, tankOut;
    public final ItemStackHandler inventory;
    public final TemperatureState temperature;
    protected int progress = 0, progressMax = 0;
    protected int rateDisplay = 0; // FE/t or mB/t, for the GUI line
    // Identity of the fluid the current progress belongs to
    // (chiller / cooling tank). Persisted with progress: if it
    // were transient, the first tick after a reload would see
    // the loaded input fluid as a "change" and wipe progress.
    protected String lastInputFluid = "";
    protected Phase7Logic.Status status = Phase7Logic.Status.IDLE;
    private final int[] guiCache = new int[13];
    private int lastSyncHash = Integer.MIN_VALUE;
    private Phase7Logic.Status lastSentStatus = null;
    private long lastPacketTick = -100;
    protected SimpleMachineBlockEntity(BlockEntityType<?> type,
            BlockPos pos, BlockState state, MachineKind kind) {
        super(type, pos, state);
        this.kind = kind;
        energy = new AtomicEnergyStorage(kind.energyCap,
            kind.maxReceive, kind.maxExtract);
        tankIn = tank(kind.tankInCap, inValidator(kind));
        tankAux = tank(kind.tankAuxCap, auxValidator(kind));
        tankOut = tank(kind.tankOutCap, outValidator(kind));
        inventory = new ItemStackHandler(2) {
            @Override protected void onContentsChanged(int slot) {
                setChanged();
            }
        };
        double maxTemp = switch (kind) {
            case BOILER -> Phase7Logic.BOILER_MAX_TEMP;
            case LAVA_HEAT_GENERATOR -> 600.0;
            default -> 100.0;
        };
        temperature = new TemperatureState(-50, maxTemp, 20, maxTemp * 0.95);
    }
    private FluidTank tank(int cap, Predicate<FluidStack> validator) {
        return new FluidTank(cap, validator) {
            @Override protected void onContentsChanged() { setChanged(); }
        };
    }
    // Tank fluid rules. Output tanks reject external fill by
    // capability view; the validator also stops bucket fill.
    private static Predicate<FluidStack> inValidator(MachineKind k) {
        return switch (k) {
            case CHILLER -> f -> Phase7Fluids.isWater(f) || Phase7Fluids.is(f, Phase7Fluids.coldWater());
            case WATER_PUMP -> Phase7Fluids::isWater;
            case COOLING_TANK -> f -> Phase7Fluids.isWater(f) || Phase7Fluids.is(f, Phase7Fluids.coldWater());
            case BOILER -> s -> Phase7Fluids.isWater(s)
                || Phase7Fluids.is(s, Phase7Fluids.scaldingWater());
            case LAVA_HEAT_GENERATOR -> Phase7Fluids::isLava;
            case ICE_CRUSHER -> s -> true;
        };
    }
    private static Predicate<FluidStack> auxValidator(MachineKind k) {
        return k == MachineKind.LAVA_HEAT_GENERATOR
            ? Phase7Fluids::isWater : s -> false;
    }
    private static Predicate<FluidStack> outValidator(MachineKind k) {
        return switch (k) {
            case CHILLER -> f -> Phase7Fluids.is(f, Phase7Fluids.coldWater()) || Phase7Fluids.is(f, Phase7Fluids.iceWater());
            case COOLING_TANK -> f -> Phase7Fluids.is(f, Phase7Fluids.coldWater()) || Phase7Fluids.is(f, Phase7Fluids.iceWater());
            case BOILER -> Phase7Fluids.only(Phase7Fluids::steam);
            case LAVA_HEAT_GENERATOR -> Phase7Fluids.only(Phase7Fluids::scaldingWater);
            default -> s -> false;
        };
    }
    /** One server tick of machine logic. Set status + rateDisplay. */
    protected abstract void machineTick(Level level, BlockPos pos,
            BlockState state);
    /**
     * Call at the top of machineTick in batch machines whose
     * recipe depends on the input fluid: a real fluid change
     * (water -> cold_water, tank emptied, ...) restarts the
     * batch, while the same fluid across a reload keeps the
     * saved progress (lastInputFluid is persisted, and legacy
     * saves without it initialise from the loaded tank).
     */
    protected final void trackInputFluid() {
        String fid = loadedInputFluidId();
        if (!fid.equals(lastInputFluid)) {
            lastInputFluid = fid;
            progress = 0;
        }
    }
    private String loadedInputFluidId() {
        return tankIn.getFluid().isEmpty() ? ""
            : net.minecraft.core.registries.BuiltInRegistries.FLUID
                .getKey(tankIn.getFluid().getFluid()).toString();
    }
    /** Ticker target wired in each block class. */
    public final void serverTick(Level level, BlockPos pos,
            BlockState state) {
        machineTick(level, pos, state);
        if(kind.tankOutCap>0 && !tankOut.isEmpty()) pushFluid(level,pos,tankOut,1000);
        syncIfChanged(level, pos, state);
    }
    public Phase7Logic.Status status() { return status; }
    public int progressPercent() {
        return progressMax <= 0 ? 0
            : Math.min(100, progress * 100 / progressMax);
    }
    public void markTransferChanged() { setChanged(); }
    /** Tank a held bucket/container interacts with, or null. */
    @Nullable public FluidTank bucketTank() {
        return switch (kind) {
            case ICE_CRUSHER -> null;
            default -> tankIn;
        };
    }
    // ---- shared transfer helpers (injector-style neighbour push) ----
    /** Push up to rate mB from a tank into neighbouring fluid caps. */
    protected int pushFluid(Level level, BlockPos pos, FluidTank tank,
            int rate) {
        int budget = rate;
        for (Direction dir : Direction.values()) {
            if (budget <= 0 || tank.isEmpty()) break;
            IFluidHandler target = level.getCapability(
                Capabilities.FluidHandler.BLOCK, pos.relative(dir),
                dir.getOpposite());
            if (target == null) continue;
            FluidStack offer = tank.drain(budget,
                IFluidHandler.FluidAction.SIMULATE);
            if (offer.isEmpty()) break;
            int filled = Math.max(0,Math.min(budget,target.fill(offer, IFluidHandler.FluidAction.EXECUTE)));
            if (filled > 0) {
                tank.drain(filled, IFluidHandler.FluidAction.EXECUTE);
                budget -= filled;
            }
        }
        return rate - budget;
    }
    /** Push up to rate FE from the buffer into neighbouring caps. */
    protected int pushEnergy(Level level, BlockPos pos, int rate) {
        int budget = Math.min(rate, energy.getEnergyStored());
        int pushed = 0;
        for (Direction dir : Direction.values()) {
            if (budget <= 0) break;
            IEnergyStorage target = level.getCapability(
                Capabilities.EnergyStorage.BLOCK, pos.relative(dir),
                dir.getOpposite());
            if (target == null || !target.canReceive()) continue;
            int accepted = Math.max(0,Math.min(budget,target.receiveEnergy(budget, false)));
            if (accepted > 0) {
                energy.extractEnergy(accepted, false);
                budget -= accepted;
                pushed += accepted;
            }
        }
        if (pushed > 0) setChanged();
        return pushed;
    }
    /** True if the whole stack fits the output slot (simulate). */
    protected boolean outputFits(ItemStack stack) {
        return inventory.insertItem(SLOT_OUT, stack, true).isEmpty();
    }
    protected void insertOutput(ItemStack stack) {
        inventory.insertItem(SLOT_OUT, stack, false);
    }
    /** Block broken: drop slot contents (fluids/energy are lost,
     *  same as most tech mods; note in guide book). */
    public void dropContents() {
        if (level == null || level.isClientSide) return;
        for (int i = 0; i < inventory.getSlots(); i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (!stack.isEmpty())
                Containers.dropItemStack(level, worldPosition.getX()+0.5,
                    worldPosition.getY()+0.5, worldPosition.getZ()+0.5, stack);
        }
        inventory.setStackInSlot(SLOT_IN, ItemStack.EMPTY);
        inventory.setStackInSlot(SLOT_OUT, ItemStack.EMPTY);
    }
    // ---- GUI ----
    /** 0 eHigh 1 eCapHigh 2 eLow 3 in/10 4 inCap/10 5 aux/10
     *  6 auxCap/10 7 out/10 8 outCap/10 9 progressPct 10 tempX10
     *  11 statusOrdinal 12 rateDisplay */
    public final ContainerData guiData = new ContainerData() {
        public int get(int i) {
            if (level != null && level.isClientSide)
                return i >= 0 && i < guiCache.length ? guiCache[i] : 0;
            return switch (i) {
                case 0 -> GuiEncoding.energyHigh(energy.getEnergyStored());
                case 1 -> GuiEncoding.energyHigh(energy.getMaxEnergyStored());
                case 2 -> GuiEncoding.energyLow(energy.getEnergyStored());
                case 3 -> GuiEncoding.fluid(tankIn.getFluidAmount());
                case 4 -> GuiEncoding.fluid(tankIn.getCapacity());
                case 5 -> GuiEncoding.fluid(tankAux.getFluidAmount());
                case 6 -> GuiEncoding.fluid(tankAux.getCapacity());
                case 7 -> GuiEncoding.fluid(tankOut.getFluidAmount());
                case 8 -> GuiEncoding.fluid(tankOut.getCapacity());
                case 9 -> progressPercent();
                case 10 -> (int) (temperature.current() * 10);
                case 11 -> status.ordinal();
                case 12 -> rateDisplay;
                default -> 0;
            };
        }
        public void set(int i, int v) {
            if (i >= 0 && i < guiCache.length) guiCache[i] = v;
        }
        public int getCount() { return guiCache.length; }
    };
    public void openGui(Player player) {
        if (player instanceof ServerPlayer sp)
            sp.openMenu(this, buf -> buf.writeBlockPos(worldPosition));
    }
    @Override public Component getDisplayName() {
        return Component.translatable(kind.langKey());
    }
    @Nullable @Override public AbstractContainerMenu createMenu(
            int id, Inventory inv, Player player) {
        return new SimpleMachineMenu(id, inv, this);
    }
    // ---- sync + NBT ----
    private void syncIfChanged(Level level, BlockPos pos, BlockState state) {
        int h = status.ordinal() * 31 + progressPercent() * 17
            + rateDisplay * 13
            + energy.getEnergyStored() / 100
            + tankIn.getFluidAmount() / 100 + tankAux.getFluidAmount() / 100
            + tankOut.getFluidAmount() / 100
            + (int) temperature.current() + tankIn.getFluid().getFluid().hashCode()*31 + tankOut.getFluid().getFluid().hashCode()*17 + tankAux.getFluid().getFluid().hashCode()*7;
        boolean statusChanged = status != lastSentStatus;
        if (h == lastSyncHash && !statusChanged) return;
        long now = level.getGameTime();
        if (!statusChanged && now - lastPacketTick < 10) return;
        lastSyncHash = h;
        lastSentStatus = status;
        lastPacketTick = now;
        setChanged();
        level.sendBlockUpdated(pos, state, state, 3);
    }
    @Override protected void saveAdditional(CompoundTag t,
            HolderLookup.Provider p) {
        super.saveAdditional(t, p);
        t.putInt("energy", energy.getEnergyStored());
        t.put("tankIn", tankIn.writeToNBT(p, new CompoundTag()));
        t.put("tankAux", tankAux.writeToNBT(p, new CompoundTag()));
        t.put("tankOut", tankOut.writeToNBT(p, new CompoundTag()));
        t.put("inv", inventory.serializeNBT(p));
        t.putInt("progress", progress);
        t.putInt("progressMax", progressMax);
        t.putString("lastInputFluid", lastInputFluid);
        t.putDouble("temperature", temperature.current());
        t.putString("status", status.name());
        saveExtra(t, p);
    }
    @Override protected void loadAdditional(CompoundTag t,
            HolderLookup.Provider p) {
        super.loadAdditional(t, p);
        // contains() guards: the update tag is a partial save.
        if (t.contains("energy")) energy.set(t.getInt("energy"));
        if (t.contains("tankIn"))
            tankIn.readFromNBT(p, t.getCompound("tankIn"));
        if (t.contains("tankAux"))
            tankAux.readFromNBT(p, t.getCompound("tankAux"));
        if (t.contains("tankOut"))
            tankOut.readFromNBT(p, t.getCompound("tankOut"));
        if (t.contains("inv")) inventory.deserializeNBT(p, t.getCompound("inv"));
        if(t.contains("progress")) progress=Math.max(0,t.getInt("progress"));
        if(t.contains("progressMax")) progressMax=Math.max(0,t.getInt("progressMax"));
        if(progressMax>0)progress=Math.min(progress,progressMax);
        // Persisted alongside progress (see trackInputFluid).
        // Legacy saves and the partial update tag lack the key:
        // adopt the loaded tank's fluid as the identity WITHOUT
        // resetting the saved progress.
        if (t.contains("lastInputFluid"))
            lastInputFluid = t.getString("lastInputFluid");
        else if (t.contains("tankIn"))
            lastInputFluid = loadedInputFluidId();
        if (t.contains("temperature"))
            temperature.set(t.getDouble("temperature"));
        try {
            status = Phase7Logic.Status.valueOf(t.getString("status"));
        } catch (Exception e) {
            status = Phase7Logic.Status.IDLE;
        }
        loadExtra(t, p);
    }
    /** Subclass NBT (burn time, cycle counters, ...). */
    protected void saveExtra(CompoundTag t, HolderLookup.Provider p) {}
    protected void loadExtra(CompoundTag t, HolderLookup.Provider p) {}
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider p) {
        CompoundTag t = super.getUpdateTag(p);
        // Fluid identities + temperature for the screen; amounts and
        // energy arrive live through ContainerData while GUI is open.
        t.put("tankIn", tankIn.writeToNBT(p, new CompoundTag()));
        t.put("tankAux", tankAux.writeToNBT(p, new CompoundTag()));
        t.put("tankOut", tankOut.writeToNBT(p, new CompoundTag()));
        t.putDouble("temperature", temperature.current());
        t.putString("status", status.name());
        return t;
    }
    @Nullable @Override public Packet<ClientGamePacketListener>
            getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
    @Override public void onDataPacket(Connection net,
            ClientboundBlockEntityDataPacket pkt, HolderLookup.Provider p) {
        loadAdditional(pkt.getTag(), p);
    }
}
