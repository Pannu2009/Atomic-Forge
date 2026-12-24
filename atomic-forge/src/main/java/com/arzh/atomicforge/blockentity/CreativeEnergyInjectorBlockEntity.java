package com.arzh.atomicforge.blockentity;
import com.arzh.atomicforge.block.CreativeEnergyInjectorBlock;
import com.arzh.atomicforge.machine.InjectorLogic;
import com.arzh.atomicforge.registry.ModRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;
/**
 * Pushes FE each tick into adjacent energy capabilities through the
 * normal capability system (accelerator Energy Port included) — it has
 * no capability of its own and cannot bypass the port. Total output is
 * capped at the configured rate across all neighbours.
 */
public class CreativeEnergyInjectorBlockEntity extends BlockEntity {
    private boolean enabled = true;
    private boolean creativePlaced = false;
    private int rateIndex = 2; // 5000 FE/t
    private int lastPushed = 0;
    public CreativeEnergyInjectorBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistries.INJECTOR_BE.get(), pos, state);
    }
    public boolean enabled() { return enabled; }
    public int rate() { return InjectorLogic.rate(rateIndex); }
    public int lastPushed() { return lastPushed; }
    public void setCreativePlaced() { creativePlaced = true; setChanged(); }
    public void toggle() { enabled = !enabled; setChanged(); sync(); }
    public void cycleRate() {
        rateIndex = InjectorLogic.nextIndex(rateIndex); setChanged(); sync();
    }
    private void sync() {
        if (level != null && !level.isClientSide)
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }
    public static void serverTick(Level level, BlockPos pos, BlockState state,
            CreativeEnergyInjectorBlockEntity be) {
        int pushed = 0;
        if (InjectorLogic.canGenerate(be.enabled, be.creativePlaced)) {
            int budget = be.rate();
            for (Direction dir : Direction.values()) {
                if (budget <= 0) break;
                IEnergyStorage target = level.getCapability(
                    Capabilities.EnergyStorage.BLOCK, pos.relative(dir),
                    dir.getOpposite());
                if (target == null || !target.canReceive()) continue;
                int accepted = target.receiveEnergy(budget, false);
                pushed += InjectorLogic.pushAmount(budget, accepted);
                budget -= accepted;
            }
        }
        be.lastPushed = pushed;
        boolean active = pushed > 0;
        if (state.hasProperty(CreativeEnergyInjectorBlock.ACTIVE)
                && state.getValue(CreativeEnergyInjectorBlock.ACTIVE) != active)
            level.setBlock(pos,
                state.setValue(CreativeEnergyInjectorBlock.ACTIVE, active), 3);
    }
    @Override protected void saveAdditional(CompoundTag t, HolderLookup.Provider p) {
        super.saveAdditional(t, p);
        t.putBoolean("enabled", enabled);
        t.putBoolean("creativePlaced", creativePlaced);
        t.putInt("rateIndex", rateIndex);
    }
    @Override protected void loadAdditional(CompoundTag t, HolderLookup.Provider p) {
        super.loadAdditional(t, p);
        enabled = !t.contains("enabled") || t.getBoolean("enabled");
        creativePlaced = t.getBoolean("creativePlaced");
        rateIndex = Math.max(0, Math.min(t.getInt("rateIndex"),
            InjectorLogic.RATES.length - 1));
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider p) {
        CompoundTag t = super.getUpdateTag(p);
        t.putBoolean("enabled", enabled);
        t.putBoolean("creativePlaced", creativePlaced);
        t.putInt("rateIndex", rateIndex);
        return t;
    }
    @Nullable @Override public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
