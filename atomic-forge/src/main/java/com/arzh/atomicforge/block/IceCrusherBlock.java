package com.arzh.atomicforge.block;
import com.arzh.atomicforge.blockentity.IceCrusherBlockEntity;
import com.arzh.atomicforge.blockentity.SimpleMachineBlockEntity;
import com.arzh.atomicforge.machine.MachineKind;
import com.arzh.atomicforge.registry.Phase7Registries;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
public class IceCrusherBlock extends SimpleMachineBlock {
    public static final MapCodec<IceCrusherBlock> CODEC =
        simpleCodec(IceCrusherBlock::new);
    public IceCrusherBlock(Properties props) {
        super(MachineKind.ICE_CRUSHER, props);
        registerFacingDefault();
    }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos,
            BlockState state) {
        return new IceCrusherBlockEntity(pos, state);
    }
    @Override protected BlockEntityType<? extends SimpleMachineBlockEntity>
            beType() {
        return Phase7Registries.ICE_CRUSHER_BE.get();
    }
}
