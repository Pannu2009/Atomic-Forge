package com.arzh.atomicforge.block;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import com.arzh.atomicforge.blockentity.AcceleratorControllerBlockEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
/** Light-grey connected glass required for accelerator chamber walls/roof.
 * Connection properties hide the frame edge shared with neighbouring
 * Atomic Glass, giving one continuous pane. The multipart blockstate
 * gates each frame strip on the neighbour on the face it is drawn on
 * (1.0.6 lane C: top/bottom strips were gated on south for every
 * rotation, drawing internal strips between connected panes -- the
 * slight line at an angle), and the edge models stagger their planes
 * 0.04-0.08 model units off the base face so strips never z-fight
 * the pane or each other at corners. */
public class AtomicGlassBlock extends Block {
    public static final BooleanProperty NORTH = BooleanProperty.create("north");
    public static final BooleanProperty SOUTH = BooleanProperty.create("south");
    public static final BooleanProperty EAST = BooleanProperty.create("east");
    public static final BooleanProperty WEST = BooleanProperty.create("west");
    public static final BooleanProperty UP = BooleanProperty.create("up");
    public static final BooleanProperty DOWN = BooleanProperty.create("down");
    public AtomicGlassBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any()
            .setValue(NORTH, false).setValue(SOUTH, false)
            .setValue(EAST, false).setValue(WEST, false)
            .setValue(UP, false).setValue(DOWN, false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(NORTH, SOUTH, EAST, WEST, UP, DOWN);
    }
    private BlockState connect(BlockGetter level, BlockPos pos, BlockState state) {
        return state
            .setValue(NORTH, level.getBlockState(pos.north()).is(this))
            .setValue(SOUTH, level.getBlockState(pos.south()).is(this))
            .setValue(EAST, level.getBlockState(pos.east()).is(this))
            .setValue(WEST, level.getBlockState(pos.west()).is(this))
            .setValue(UP, level.getBlockState(pos.above()).is(this))
            .setValue(DOWN, level.getBlockState(pos.below()).is(this));
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return connect(ctx.getLevel(), ctx.getClickedPos(), defaultBlockState());
    }
    @Override protected BlockState updateShape(BlockState state, Direction dir,
            BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return connect(level, pos, state);
    }
    // Glass holds no controller link, so notify by footprint: breaking
    // a pane (player, explosion, piston) unforms the accelerator on
    // the next tick, placing the last pane forms it. Deferred via
    // requestRevalidate because the new state is not in place yet
    // while onRemove/onPlace run.
    @Override protected void onPlace(BlockState state, Level level, BlockPos pos,
            BlockState oldState, boolean moved) {
        super.onPlace(state, level, pos, oldState, moved);
        if (!state.is(oldState.getBlock()))
            AcceleratorControllerBlockEntity
                .notifyStructureBlockChanged(level, pos);
    }
    @Override protected void onRemove(BlockState state, Level level, BlockPos pos,
            BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()))
            AcceleratorControllerBlockEntity
                .notifyStructureBlockChanged(level, pos);
        super.onRemove(state, level, pos, newState, moved);
    }
    @Override public boolean skipRendering(BlockState state, BlockState neighbor, Direction dir) {
        return neighbor.is(this) || super.skipRendering(state, neighbor, dir);
    }
    @Override protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }
    @Override protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return 0;
    }
}
