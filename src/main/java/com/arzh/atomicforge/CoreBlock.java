package com.arzh.atomicforge;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

// Accelerator Core: sits in the centre of the coil ring. When the
// controller outside the ring finds a complete ring, the core switches
// to its formed model with a glowing beam column.
public class CoreBlock extends Block {
    public static final MapCodec<CoreBlock> CODEC = simpleCodec(CoreBlock::new);
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");

    public CoreBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FORMED, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FORMED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos,
                                  CollisionContext context) {
        return Block.box(1, 0, 1, 15, 16, 15);
    }
}
