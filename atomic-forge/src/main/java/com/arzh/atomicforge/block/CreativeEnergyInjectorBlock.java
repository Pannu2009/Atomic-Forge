package com.arzh.atomicforge.block;
import com.arzh.atomicforge.blockentity.CreativeEnergyInjectorBlockEntity;
import com.arzh.atomicforge.registry.ModRegistries;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;
/**
 * Creative-only FE source for testing. Pushes FE into neighbouring
 * energy capabilities (the accelerator Energy Port) at a configurable
 * rate. Right-click (creative) toggles on/off, sneak-right-click cycles
 * the rate. Survival players cannot configure it, and an injector not
 * placed by a creative player never generates.
 */
public class CreativeEnergyInjectorBlock extends BaseEntityBlock {
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    public static final MapCodec<CreativeEnergyInjectorBlock> CODEC =
        simpleCodec(CreativeEnergyInjectorBlock::new);
    public CreativeEnergyInjectorBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any()
            .setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH)
            .setValue(ACTIVE, false));
    }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(HorizontalDirectionalBlock.FACING, ACTIVE);
    }
    @Nullable @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(HorizontalDirectionalBlock.FACING,
            ctx.getHorizontalDirection().getOpposite());
    }
    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state,
            @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && placer instanceof Player p && p.isCreative()
                && level.getBlockEntity(pos) instanceof CreativeEnergyInjectorBlockEntity be)
            be.setCreativePlaced();
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CreativeEnergyInjectorBlockEntity(pos, state);
    }
    @Override protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level,
            BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide
                && level.getBlockEntity(pos) instanceof CreativeEnergyInjectorBlockEntity be) {
            if (!player.isCreative()) {
                player.displayClientMessage(Component.translatable(
                    "message.atomicforge.injector_creative_only"), true);
            } else if (player.isShiftKeyDown()) {
                be.cycleRate();
                player.displayClientMessage(Component.translatable(
                    "message.atomicforge.injector_rate", be.rate()), true);
            } else {
                be.toggle();
                player.displayClientMessage(Component.translatable(
                    be.enabled() ? "message.atomicforge.injector_on"
                                 : "message.atomicforge.injector_off",
                    be.rate()), true);
            }
        }
        return InteractionResult.SUCCESS;
    }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return createTickerHelper(type, ModRegistries.INJECTOR_BE.get(),
            CreativeEnergyInjectorBlockEntity::serverTick);
    }
}
