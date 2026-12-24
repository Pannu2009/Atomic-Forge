package com.arzh.atomicforge.block;
import com.arzh.atomicforge.blockentity.SimpleMachineBlockEntity;
import com.arzh.atomicforge.machine.MachineKind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidUtil;
import org.jetbrains.annotations.Nullable;
/**
 * Shared block for Phase 7 machines: horizontal facing (matches
 * the assets chunk blockstates, which have facing variants only —
 * no active property), right-click opens the GUI, right-click
 * with a bucket/fluid container interacts with the input tank,
 * breaking drops slot contents. Subclasses are one-liners that
 * supply the kind, codec, block entity and its type.
 * SteamPipeBlock overrides facing with an axis property.
 */
public abstract class SimpleMachineBlock extends BaseEntityBlock {
    public static final net.minecraft.world.level.block.state
        .properties.DirectionProperty FACING =
        HorizontalDirectionalBlock.FACING;
    public final MachineKind kind;
    protected SimpleMachineBlock(MachineKind kind, Properties props) {
        super(props);
        this.kind = kind;
    }
    protected abstract BlockEntityType<? extends SimpleMachineBlockEntity>
        beType();
    @Override protected void createBlockStateDefinition(
            StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING);
    }
    @Nullable @Override public BlockState getStateForPlacement(
            BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING,
            ctx.getHorizontalDirection().getOpposite());
    }
    @Override protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack,
            BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (stack.getCapability(Capabilities.FluidHandler.ITEM) == null)
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof SimpleMachineBlockEntity be) {
            // Empty container drains output first; full container fills input/aux.
            if (!be.tankOut.isEmpty() && FluidUtil.interactWithFluidHandler(player, hand, be.tankOut))
                return ItemInteractionResult.SUCCESS;
            if (be.bucketTank()!=null && FluidUtil.interactWithFluidHandler(player, hand, be.bucketTank()))
                return ItemInteractionResult.SUCCESS;
            if (be.tankAux.getCapacity()>0 && FluidUtil.interactWithFluidHandler(player, hand, be.tankAux))
                return ItemInteractionResult.SUCCESS;
            return ItemInteractionResult.FAIL;
        }
        return ItemInteractionResult.SUCCESS;
    }
    @Override protected InteractionResult useWithoutItem(BlockState state,
            Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide
                && level.getBlockEntity(pos)
                    instanceof SimpleMachineBlockEntity be)
            be.openGui(player);
        return InteractionResult.SUCCESS;
    }
    @Override protected void onRemove(BlockState state, Level level,
            BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock())
                && level.getBlockEntity(pos)
                    instanceof SimpleMachineBlockEntity be)
            be.dropContents();
        super.onRemove(state, level, pos, newState, moved);
    }
    /** Comparator reads the fullest tank, else the energy buffer. */
    @Override protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }
    @Override protected int getAnalogOutputSignal(BlockState state,
            Level level, BlockPos pos) {
        if (!(level.getBlockEntity(pos)
                instanceof SimpleMachineBlockEntity be))
            return 0;
        double fraction = 0;
        if (be.tankIn.getCapacity() > 0)
            fraction = Math.max(fraction, (double)
                be.tankIn.getFluidAmount() / be.tankIn.getCapacity());
        if (be.tankOut.getCapacity() > 0)
            fraction = Math.max(fraction, (double)
                be.tankOut.getFluidAmount() / be.tankOut.getCapacity());
        if (fraction == 0 && be.energy.getMaxEnergyStored() > 0)
            fraction = (double) be.energy.getEnergyStored()
                / be.energy.getMaxEnergyStored();
        return (int) Math.round(fraction * 15);
    }
    @Override public <T extends BlockEntity> BlockEntityTicker<T>
            getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        @SuppressWarnings("unchecked")
        BlockEntityType<SimpleMachineBlockEntity> own =
            (BlockEntityType<SimpleMachineBlockEntity>) beType();
        return createTickerHelper(type, own,
            (l, p, s, be) -> be.serverTick(l, p, s));
    }
    /** Default facing state; called from subclass constructors. */
    protected void registerFacingDefault() {
        registerDefaultState(stateDefinition.any()
            .setValue(FACING, Direction.NORTH));
    }
}
