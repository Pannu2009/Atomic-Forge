package com.arzh.atomiccore.machine;
import com.arzh.atomiccore.multiblock.MultiblockDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;
/**
 * Controller base: owns shared MachineState, validates its multiblock,
 * syncs to clients only when values change. Server authoritative.
 */
public abstract class AbstractMachineBlockEntity extends BlockEntity {
    public final MachineState state;
    public final ItemStackHandler inventory;
    protected int tickCount=0; private int lastSyncHash=Integer.MIN_VALUE;
    protected AbstractMachineBlockEntity(BlockEntityType<?> type,BlockPos pos,BlockState bs,
                                         MachineState state,int slots){
        super(type,pos,bs); this.state=state;
        this.inventory=new ItemStackHandler(slots){@Override protected void onContentsChanged(int s){setChanged();}};
    }
    public abstract MultiblockDefinition definition();
    /** Called every server tick after structure revalidation. */
    protected abstract void machineTick();
    public static void serverTick(Level level,BlockPos pos,BlockState bs,AbstractMachineBlockEntity be){
        be.tickCount++;
        if(be.tickCount%20==1)be.revalidate();
        be.machineTick();
        be.syncIfChanged();
    }
    public void revalidate(){
        if(level==null)return;
        boolean was=state.formed;
        state.formed=definition().validate(level,worldPosition).formed();
        if(state.formed!=was){onFormedChanged(state.formed);setChanged();}
    }
    protected void onFormedChanged(boolean formed){}
    /** Efficient sync: block update packet only when the state hash changes. */
    public void syncIfChanged(){
        if(level==null||level.isClientSide)return;
        int h=state.syncHash()*31+inventory.getStackInSlot(0).getCount();
        if(h!=lastSyncHash){lastSyncHash=h;setChanged();
            level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),3);}
    }
    /** GUI data: energy,energyCap,pressureX10,tempX10,progressPct,inFluid,inCap,formed,statusOrdinal */
    public final ContainerData data=new ContainerData(){
        public int get(int i){return switch(i){
            case 0->state.energy.getEnergyStored(); case 1->state.energy.getMaxEnergyStored();
            case 2->(int)(state.pressure.current()*10); case 3->(int)(state.temperature.current()*10);
            case 4->progressPercent(); case 5->state.inputTank.getFluidAmount();
            case 6->state.inputTank.getCapacity(); case 7->state.formed?1:0;
            case 8->state.status.ordinal(); default->0;};}
        public void set(int i,int v){}
        public int getCount(){return 9;}
    };
    protected int progressPercent(){return 0;}
    @Override protected void saveAdditional(CompoundTag t,HolderLookup.Provider p){
        super.saveAdditional(t,p); t.put("state",state.save(p)); t.put("inv",inventory.serializeNBT(p));}
    @Override protected void loadAdditional(CompoundTag t,HolderLookup.Provider p){
        super.loadAdditional(t,p);
        if(t.contains("state"))state.load(t.getCompound("state"),p);
        if(t.contains("inv"))inventory.deserializeNBT(p,t.getCompound("inv"));}
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider p){
        CompoundTag t=super.getUpdateTag(p); t.put("state",state.save(p)); return t;}
    @Override public Packet<ClientGamePacketListener> getUpdatePacket(){
        return ClientboundBlockEntityDataPacket.create(this);}
    @Override public void onDataPacket(Connection net,ClientboundBlockEntityDataPacket pkt,HolderLookup.Provider p){
        loadAdditional(pkt.getTag(),p);}
}
