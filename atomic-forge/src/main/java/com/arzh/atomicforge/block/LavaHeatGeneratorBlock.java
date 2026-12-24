package com.arzh.atomicforge.block;
import com.arzh.atomicforge.blockentity.LavaHeatGeneratorBlockEntity;
import com.arzh.atomicforge.blockentity.SimpleMachineBlockEntity;
import com.arzh.atomicforge.machine.MachineKind;
import com.arzh.atomicforge.registry.Phase7Registries;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
public class LavaHeatGeneratorBlock extends SimpleMachineBlock {
    public static final MapCodec<LavaHeatGeneratorBlock> CODEC =
        simpleCodec(LavaHeatGeneratorBlock::new);
    public LavaHeatGeneratorBlock(Properties props) {
        super(MachineKind.LAVA_HEAT_GENERATOR, props);
        registerFacingDefault();
    }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos,
            BlockState state) {
        return new LavaHeatGeneratorBlockEntity(pos, state);
    }
    @Override protected BlockEntityType<? extends SimpleMachineBlockEntity>
            beType() {
        return Phase7Registries.LAVA_HEAT_GENERATOR_BE.get();
    }
}
