package com.arzh.atomicforge.block;
import com.arzh.atomicforge.blockentity.ChillerBlockEntity;
import com.arzh.atomicforge.blockentity.SimpleMachineBlockEntity;
import com.arzh.atomicforge.machine.MachineKind;
import com.arzh.atomicforge.registry.Phase7Registries;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
public class ChillerBlock extends SimpleMachineBlock {
    public static final MapCodec<ChillerBlock> CODEC =
        simpleCodec(ChillerBlock::new);
    public ChillerBlock(Properties props) {
        super(MachineKind.CHILLER, props);
        registerFacingDefault();
    }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos,
            BlockState state) {
        return new ChillerBlockEntity(pos, state);
    }
    @Override protected BlockEntityType<? extends SimpleMachineBlockEntity>
            beType() {
        return Phase7Registries.CHILLER_BE.get();
    }
}
