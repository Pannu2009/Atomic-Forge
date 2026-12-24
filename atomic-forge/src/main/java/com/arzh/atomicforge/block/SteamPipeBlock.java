package com.arzh.atomicforge.block;
import com.arzh.atomicforge.blockentity.SimpleMachineBlockEntity;
import com.arzh.atomicforge.blockentity.SteamPipeBlockEntity;
import com.arzh.atomicforge.machine.MachineKind;
import com.arzh.atomicforge.registry.Phase7Registries;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
/**
 * Steam pipe: axis-oriented like a log (matches the assets chunk
 * blockstate axis=y/z/x variants and pipe model). The block
 * entity buffer transfers on all six sides regardless of axis;
 * axis is visual/placement only in this draft.
 * TODO(integration): connection-state model + shape, or keep
 * axis pipes and document that elbows are just axis changes.
 */
public class SteamPipeBlock extends SimpleMachineBlock {
    public static final EnumProperty<Direction.Axis> AXIS =
        RotatedPillarBlock.AXIS;
    public static final MapCodec<SteamPipeBlock> CODEC =
        simpleCodec(SteamPipeBlock::new);
    private static final VoxelShape SHAPE_Y = Shapes.or(
        Block.box(4, 0, 4, 12, 16, 12));
    private static final VoxelShape SHAPE_X = Shapes.or(
        Block.box(0, 4, 4, 16, 12, 12));
    private static final VoxelShape SHAPE_Z = Shapes.or(
        Block.box(4, 4, 0, 12, 12, 16));
    public SteamPipeBlock(Properties props) {
        super(MachineKind.STEAM_PIPE, props);
        registerDefaultState(stateDefinition.any()
            .setValue(AXIS, Direction.Axis.Y));
    }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }
    @Override protected void createBlockStateDefinition(
            StateDefinition.Builder<Block, BlockState> b) {
        b.add(AXIS); // no FACING: pipe orientation is the axis
    }
    @Nullable @Override public BlockState getStateForPlacement(
            BlockPlaceContext ctx) {
        return defaultBlockState().setValue(AXIS,
            ctx.getClickedFace().getAxis());
    }
    @Override protected VoxelShape getShape(BlockState state,
            BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return switch (state.getValue(AXIS)) {
            case X -> SHAPE_X;
            case Z -> SHAPE_Z;
            default -> SHAPE_Y;
        };
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos,
            BlockState state) {
        return new SteamPipeBlockEntity(pos, state);
    }
    @Override protected BlockEntityType<? extends SimpleMachineBlockEntity>
            beType() {
        return Phase7Registries.STEAM_PIPE_BE.get();
    }
}
