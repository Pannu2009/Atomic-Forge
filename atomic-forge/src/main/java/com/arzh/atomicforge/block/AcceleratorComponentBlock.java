package com.arzh.atomicforge.block;
import com.arzh.atomicforge.blockentity.AcceleratorComponentBlockEntity;
import com.arzh.atomicforge.blockentity.AcceleratorControllerBlockEntity;
import com.arzh.atomicforge.multiblock.ComponentKind;
import com.arzh.atomicforge.registry.ModRegistries;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;
/** Coil / frame / port block. Formed state swaps to the energised model. */
public class AcceleratorComponentBlock extends BaseEntityBlock {
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");
    public static final BooleanProperty NORTH = BooleanProperty.create("north");
    public static final BooleanProperty SOUTH = BooleanProperty.create("south");
    public static final BooleanProperty EAST = BooleanProperty.create("east");
    public static final BooleanProperty WEST = BooleanProperty.create("west");
    private final ComponentKind kind;
    public AcceleratorComponentBlock(ComponentKind kind, Properties props) {
        super(props);
        this.kind = kind;
        registerDefaultState(stateDefinition.any()
            .setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH)
            .setValue(FORMED, false)
            .setValue(NORTH, false).setValue(SOUTH, false)
            .setValue(EAST, false).setValue(WEST, false));
    }
    public ComponentKind kind() { return kind; }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(p -> new AcceleratorComponentBlock(kind, p));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(HorizontalDirectionalBlock.FACING, FORMED, NORTH, SOUTH, EAST, WEST);
    }
    @Nullable @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return connect(ctx.getLevel(), ctx.getClickedPos(),
            defaultBlockState().setValue(HorizontalDirectionalBlock.FACING,
                ctx.getHorizontalDirection().getOpposite()));
    }
    private boolean coilAt(BlockGetter level, BlockPos pos) {
        return kind == ComponentKind.COIL
            && level.getBlockState(pos).getBlock() instanceof AcceleratorComponentBlock b
            && b.kind() == ComponentKind.COIL;
    }
    private BlockState connect(BlockGetter level, BlockPos pos, BlockState state) {
        return state.setValue(NORTH, coilAt(level, pos.north()))
            .setValue(SOUTH, coilAt(level, pos.south()))
            .setValue(EAST, coilAt(level, pos.east()))
            .setValue(WEST, coilAt(level, pos.west()));
    }
    @Override protected BlockState updateShape(BlockState state, Direction dir,
            BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return connect(level, pos, state);
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AcceleratorComponentBlockEntity(pos, state);
    }
    @Override protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level,
            BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty())
            return InteractionResult.PASS;
        if (!level.isClientSide
                && level.getBlockEntity(pos) instanceof AcceleratorComponentBlockEntity be) {
            AcceleratorControllerBlockEntity c = be.linkedController();
            if (c != null) c.openGui(player);
        }
        return InteractionResult.SUCCESS;
    }
    // Placing the final coil/port/frame forms the structure: the new
    // component is not linked yet, so notify by footprint.
    @Override protected void onPlace(BlockState state, Level level, BlockPos pos,
            BlockState oldState, boolean moved) {
        super.onPlace(state, level, pos, oldState, moved);
        if (!state.is(oldState.getBlock()))
            AcceleratorControllerBlockEntity
                .notifyStructureBlockChanged(level, pos);
    }
    @Override protected void onRemove(BlockState state, Level level, BlockPos pos,
            BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock())) {
            if (level.getBlockEntity(pos) instanceof AcceleratorComponentBlockEntity be) {
                AcceleratorControllerBlockEntity c = be.linkedController();
                if (c != null) c.requestRevalidate();
            }
            // Footprint fallback (unlinked port, or controller chunk
            // unloaded so the link could not resolve) plus immediate
            // capability invalidation so pipes drop this port's
            // handler instead of keeping a stale one.
            AcceleratorControllerBlockEntity
                .notifyStructureBlockChanged(level, pos);
            if (!level.isClientSide) level.invalidateCapabilities(pos);
        }
        super.onRemove(state, level, pos, newState, moved);
    }
}
