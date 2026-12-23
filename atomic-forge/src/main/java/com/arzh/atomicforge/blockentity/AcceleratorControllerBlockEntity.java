package com.arzh.atomicforge.blockentity;
import com.arzh.atomicforge.block.AcceleratorComponentBlock;
import com.arzh.atomicforge.block.AcceleratorControllerBlock;
import com.arzh.atomicforge.menu.AcceleratorMenu;
import com.arzh.atomicforge.multiblock.AcceleratorLayout;
import com.arzh.atomicforge.multiblock.AcceleratorMultiblock;
import com.arzh.atomicforge.multiblock.AcceleratorSize;
import com.arzh.atomicforge.multiblock.ComponentKind;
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
import net.minecraft.server.level.ServerPlayer;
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

    public AcceleratorControllerBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistries.CONTROLLER_BE.get(), pos, state,
            new MachineState(4_000_000, 64_000, 250.0, 1200.0), 4);
    }
    @Override public MultiblockDefinition definition() {
        for (AcceleratorSize s : AcceleratorSize.values())
            if (s.size() == formedSize) return AcceleratorMultiblock.definition(s);
        return AcceleratorMultiblock.definition(AcceleratorSize.EXPERIMENTAL);
    }
    public int formedSize() { return formedSize; }
    public int portCount(ComponentKind kind) { return portCounts.getOrDefault(kind, 0); }
    public void requestRevalidate() { revalidateRequested = true; }
    @Override protected void machineTick() {
        if (revalidateRequested) { revalidateRequested = false; revalidate(); }
        state.temperature.driftToAmbient(0.05);
        if (!state.formed) state.pressure.remove(0.1);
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
        Map<ComponentKind, Integer> ports = new EnumMap<>(ComponentKind.class);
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
                        if (st.getBlock() instanceof AcceleratorComponentBlock b
                                && b.kind().isPort())
                            ports.merge(b.kind(), 1, Integer::sum);
                    }
                }
                case INTERIOR -> {
                    totalCells++;
                    if (st.isAir() || st.canBeReplaced()) matchedCells++;
                }
            }
        }
        return new Attempt(size, cx, matchedCells, totalCells,
            matchedCells == totalCells && !conflict, conflict, components, ports);
    }
    private boolean claimedByOther(BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof AcceleratorComponentBlockEntity be
                && be.controllerPos != null && !be.controllerPos.equals(worldPosition)) {
            AcceleratorControllerBlockEntity other = be.linkedController();
            return other != null && other.state.formed;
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
        matched = best.matched(); total = best.total();
        portCounts.clear(); portCounts.putAll(best.ports());
        if (best.complete()) {
            formedSize = best.size().size();
            state.formed = true;
            state.status = MachineStatus.IDLE;
            linkAll(best.components());
            if (!wasFormed) setFormedVisuals(best.components(), true);
        } else {
            if (wasFormed) {
                setFormedVisuals(linkedCells, false);
                unlinkAll(linkedCells);
            }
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
    @Override public void syncIfChanged() {
        super.syncIfChanged();
        if (level == null || level.isClientSide) return;
        int h = formedSize * 31 + matched * 7 + total
            + portCounts.values().stream().mapToInt(Integer::intValue).sum() * 131;
        if (h != lastExtraHash) {
            lastExtraHash = h;
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }
    /** GUI data (16): energy,cap,pressureX10,tempX10,formed,status,size,
     *  energyPorts,itemIn,itemOut,fluidIn,fluidOut,inFluid,inCap,outFluid,matchedPct */
    public final ContainerData guiData = new ContainerData() {
        public int get(int i) {
            return switch (i) {
                case 0 -> state.energy.getEnergyStored();
                case 1 -> state.energy.getMaxEnergyStored();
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
                case 12 -> state.inputTank.getFluidAmount();
                case 13 -> state.inputTank.getCapacity();
                case 14 -> state.outputTank.getFluidAmount();
                case 15 -> total == 0 ? 0 : matched * 100 / total;
                default -> 0;
            };
        }
        public void set(int i, int v) {}
        public int getCount() { return 16; }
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
        revalidateRequested = true;
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider p) {
        CompoundTag t = super.getUpdateTag(p);
        t.putInt("formedSize", formedSize);
        return t;
    }
}
