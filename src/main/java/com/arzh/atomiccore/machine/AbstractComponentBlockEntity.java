package com.arzh.atomiccore.machine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
/**
 * Structure component/port. Holds no machine state of its own; it
 * resolves its controller and delegates to the shared state.
 */
public abstract class AbstractComponentBlockEntity extends BlockEntity {
    @Nullable public BlockPos controllerPos;
    protected AbstractComponentBlockEntity(BlockEntityType<?> type,BlockPos pos,BlockState bs){super(type,pos,bs);}
    @Nullable public AbstractMachineBlockEntity controller(){
        if(level==null)return null;
        if(controllerPos!=null&&level.getBlockEntity(controllerPos) instanceof AbstractMachineBlockEntity m)return m;
        // Fallback scan nearby for a controller whose structure includes this pos.
        for(int dx=-8;dx<=8;dx++)for(int dy=-4;dy<=4;dy++)for(int dz=-8;dz<=8;dz++){
            BlockPos p=worldPosition.offset(dx,dy,dz);
            if(level.getBlockEntity(p) instanceof AbstractMachineBlockEntity m
               && m.definition().cells().stream().anyMatch(c->p.offset(c.offset()).equals(worldPosition))){
                controllerPos=p; return m;}
        }
        return null;
    }
    @Override protected void saveAdditional(CompoundTag t,HolderLookup.Provider p){
        super.saveAdditional(t,p); if(controllerPos!=null)t.putLong("controller",controllerPos.asLong());}
    @Override protected void loadAdditional(CompoundTag t,HolderLookup.Provider p){
        super.loadAdditional(t,p); if(t.contains("controller"))controllerPos=BlockPos.of(t.getLong("controller"));}
}
