package com.arzh.atomicforge.block;
import com.arzh.atomicforge.blockentity.AcceleratorControllerBlockEntity;
import com.arzh.atomicforge.registry.ModRegistries;
import com.arzh.atomiccore.machine.AbstractMachineBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
/** Placeholder controller. Real accelerator structure arrives in a later phase. */
public class AcceleratorControllerBlock extends BaseEntityBlock {
    public static final MapCodec<AcceleratorControllerBlock> CODEC =
        simpleCodec(AcceleratorControllerBlock::new);
    public AcceleratorControllerBlock(Properties props) { super(props); }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AcceleratorControllerBlockEntity(pos, state);
    }
    @Override protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return createTickerHelper(type, ModRegistries.CONTROLLER_BE.get(),
            AbstractMachineBlockEntity::serverTick);
    }
}
