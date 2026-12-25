package com.arzh.atomicforge.pipe;

import com.arzh.atomicforge.pipe.PipeLogic.Kind;
import com.arzh.atomicforge.pipe.PipeLogic.Resource;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;

/**
 * A pipe segment. Plain segments have no block entity; one is created only
 * while at least one face is set to extract.
 */
public class PipeBlock extends Block implements EntityBlock {
    public static final Map<Direction, EnumProperty<PipeSide>> SIDES = new EnumMap<>(Direction.class);
    static {
        for (Direction d : Direction.values())
            SIDES.put(d, EnumProperty.create(d.getName(), PipeSide.class));
    }
    private static final Map<BlockState, VoxelShape> SHAPES = new ConcurrentHashMap<>();

    public final Kind kind;

    public PipeBlock(Kind kind, Properties props) {
        super(props);
        this.kind = kind;
        BlockState state = stateDefinition.any();
        for (Direction d : Direction.values()) state = state.setValue(SIDES.get(d), PipeSide.NONE);
        registerDefaultState(state);
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        for (Direction d : Direction.values()) b.add(SIDES.get(d));
    }

    static boolean extracts(BlockState state) {
        for (Direction d : Direction.values())
            if (state.getValue(SIDES.get(d)) == PipeSide.EXTRACT) return true;
        return false;
    }

    private boolean machineAt(Level level, BlockPos pos, Direction face) {
        return kind.carries(Resource.ITEM)
                && level.getCapability(Capabilities.ItemHandler.BLOCK, pos, face) != null
            || kind.carries(Resource.FLUID)
                && level.getCapability(Capabilities.FluidHandler.BLOCK, pos, face) != null
            || kind.carries(Resource.ENERGY)
                && level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, face) != null;
    }

    /** What face d should look like now. OFF and EXTRACT are player choices and stick. */
    private PipeSide detect(Level level, BlockPos pos, Direction d, PipeSide current) {
        if (current == PipeSide.OFF || current == PipeSide.EXTRACT) return current;
        BlockPos next = pos.relative(d);
        if (!level.isLoaded(next)) return current;
        BlockState other = level.getBlockState(next);
        if (other.getBlock() instanceof PipeBlock pipe) {
            return kind.joins(pipe.kind)
                && other.getValue(SIDES.get(d.getOpposite())) != PipeSide.OFF
                ? PipeSide.LINK : PipeSide.NONE;
        }
        return machineAt(level, next, d.getOpposite()) ? PipeSide.LINK : PipeSide.NONE;
    }

    private BlockState connect(Level level, BlockPos pos, BlockState state) {
        for (Direction d : Direction.values())
            state = state.setValue(SIDES.get(d), detect(level, pos, d, state.getValue(SIDES.get(d))));
        return state;
    }

    /**
     * Recompute auto faces. Only an actual state change records a
     * scoped network change; a neighbour event that changes nothing
     * here (redstone, a machine filling up) invalidates nothing.
     */
    private void refresh(BlockState state, Level level, BlockPos pos) {
        if (level.isClientSide) return;
        BlockState next = connect(level, pos, state);
        if (next != state) {
            level.setBlock(pos, next, Block.UPDATE_ALL);
            PipeNetwork.changed(level, pos);
        }
        // One poll chain per pipe, however many neighbour events fire.
        if (level instanceof net.minecraft.server.level.ServerLevel server
                && needsPoll(level, pos, level.getBlockState(pos))
                && !server.getBlockTicks().hasScheduledTick(pos, this))
            level.scheduleTick(pos, this, POLL_TICKS);
    }

    /**
     * A NONE face can become connectable without any neighbour event:
     * a multiblock structure forms and its port gains a capability,
     * or a chunk loads. OFF and EXTRACT are player choices and never
     * auto-reconnect. Poll while a NONE face looks at a non-air,
     * non-pipe block (or anything faces an unloaded chunk), so the
     * pipe reconnects on its own when the capability appears.
     */
    private static final int POLL_TICKS = 40;

    private boolean needsPoll(Level level, BlockPos pos, BlockState state) {
        for (Direction d : Direction.values()) {
            PipeSide side = state.getValue(SIDES.get(d));
            if (side == PipeSide.OFF || side == PipeSide.EXTRACT) continue;
            BlockPos next = pos.relative(d);
            if (!level.isLoaded(next)) return true;
            if (side == PipeSide.NONE) {
                BlockState other = level.getBlockState(next);
                if (!other.isAir() && !(other.getBlock() instanceof PipeBlock))
                    return true;
            }
        }
        return false;
    }

    @Override public void tick(BlockState state, net.minecraft.server.level.ServerLevel level,
            BlockPos pos, net.minecraft.util.RandomSource random) {
        refresh(state, level, pos);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return connect(ctx.getLevel(), ctx.getClickedPos(), defaultBlockState());
    }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos,
            BlockState old, boolean moved) {
        if (!old.is(this)) refresh(state, level, pos);
    }

    @Override protected void neighborChanged(BlockState state, Level level, BlockPos pos,
            Block block, BlockPos from, boolean moved) {
        refresh(level.getBlockState(pos), level, pos);
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos,
            BlockState next, boolean moved) {
        if (!state.is(next.getBlock())) {
            if (level.getBlockEntity(pos) instanceof PipeExtractorBlockEntity be) be.dropContents();
            PipeNetwork.changed(level, pos);
        }
        super.onRemove(state, level, pos, next, moved);
    }

    // ---- shape ----

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level,
            BlockPos pos, CollisionContext context) {
        return SHAPES.computeIfAbsent(state, PipeBlock::shape);
    }

    private static VoxelShape shape(BlockState state) {
        VoxelShape shape = Block.box(5, 5, 5, 11, 11, 11);
        for (Direction d : Direction.values()) {
            PipeSide side = state.getValue(SIDES.get(d));
            if (!side.visible()) continue;
            double lo = side == PipeSide.EXTRACT ? 4 : 5, hi = 16 - lo;
            double nx = d.getStepX(), ny = d.getStepY(), nz = d.getStepZ();
            VoxelShape arm = Block.box(
                nx < 0 ? 0 : nx > 0 ? 11 : lo, ny < 0 ? 0 : ny > 0 ? 11 : lo,
                nz < 0 ? 0 : nz > 0 ? 11 : lo,
                nx > 0 ? 16 : nx < 0 ? 5 : hi, ny > 0 ? 16 : ny < 0 ? 5 : hi,
                nz > 0 ? 16 : nz < 0 ? 5 : hi);
            shape = Shapes.or(shape, arm);
        }
        return shape;
    }

    // ---- interaction ----

    /** The arm that was clicked, or the clicked face when the centre was hit. */
    private static Direction clicked(BlockPos pos, BlockHitResult hit) {
        Vec3 v = hit.getLocation().subtract(Vec3.atCenterOf(pos));
        double ax = Math.abs(v.x), ay = Math.abs(v.y), az = Math.abs(v.z);
        if (Math.max(ax, Math.max(ay, az)) <= 0.19) return hit.getDirection();
        if (ax >= ay && ax >= az) return v.x > 0 ? Direction.EAST : Direction.WEST;
        if (ay >= az) return v.y > 0 ? Direction.UP : Direction.DOWN;
        return v.z > 0 ? Direction.SOUTH : Direction.NORTH;
    }

    private static void say(Player player, String text) {
        player.displayClientMessage(Component.literal(text), true);
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state,
            Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        boolean wrench = stack.getItem() instanceof PipeWrenchItem;
        if (!wrench && !(stack.getItem() instanceof PipeUpgradeItem))
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        Direction d = clicked(pos, hit);
        if (wrench && player.isShiftKeyDown()) {
            cycleDistribution(level, pos, d, player);
        } else if (wrench) {
            cycleSide(state, level, pos, d, player);
        } else if (state.getValue(SIDES.get(d)) == PipeSide.EXTRACT
                && level.getBlockEntity(pos) instanceof PipeExtractorBlockEntity be) {
            PipeTier tier = ((PipeUpgradeItem) stack.getItem()).tier;
            if (be.side(d).tier == tier) {
                say(player, "That upgrade is already installed");
            } else {
                be.takeUpgrade(d, player);
                boolean reset = be.side(d).setTier(tier);
                be.sync();
                if (!player.getAbilities().instabuild) stack.shrink(1);
                say(player, "Installed " + tier.name().toLowerCase(java.util.Locale.ROOT)
                    + " upgrade" + (reset ? " (unsupported settings reset)" : ""));
            }
        } else {
            say(player, "Upgrades go on an extracting side (use the Pipe Wrench first)");
        }
        return ItemInteractionResult.SUCCESS;
    }

    /**
     * Empty hand on an extracting side opens the tabbed settings GUI
     * (redstone, distribution, filters). Sneaking takes the upgrade out.
     */
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level,
            BlockPos pos, Player player, BlockHitResult hit) {
        Direction d = clicked(pos, hit);
        if (state.getValue(SIDES.get(d)) != PipeSide.EXTRACT) return InteractionResult.PASS;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof PipeExtractorBlockEntity be) {
            if (player.isShiftKeyDown()) {
                boolean had = be.side(d).tier != PipeTier.NONE;
                boolean reset = be.eject(d, player);
                say(player, !had ? "No upgrade installed"
                    : "Upgrade removed" + (reset ? " (settings reset)" : ""));
            } else {
                be.openGui(player, d);
            }
        }
        return InteractionResult.SUCCESS;
    }

    private void cycleDistribution(Level level, BlockPos pos, Direction d, Player player) {
        if (level.getBlockEntity(pos) instanceof PipeExtractorBlockEntity be
                && be.getBlockState().getValue(SIDES.get(d)) == PipeSide.EXTRACT) {
            var side = be.side(d);
            if (!side.tier.distributionControl()
                    && side.distribution == PipeLogic.Distribution.ROUND_ROBIN) {
                say(player, "Distribution modes need an Improved upgrade or better");
                return;
            }
            var modes = PipeLogic.Distribution.values();
            side.distribution = modes[(side.distribution.ordinal() + 1) % modes.length];
            be.sync();
            say(player, side.distribution.label);
        } else {
            say(player, "Sneak-click an extracting side to change distribution");
        }
    }

    /**
     * Machine face: link, extract, off. Pipe face: link, off.
     *
     * Pipe-to-pipe joints merge and split as one joint (both ends
     * LINK or both OFF), with one exception: a neighbour face set to
     * EXTRACT is never overwritten from this end. Overwriting it used
     * to trap that side's upgrade and settings in a block entity with
     * no extracting face left to reach them through. Wrench the
     * extracting face itself instead.
     */
    private void cycleSide(BlockState state, Level level, BlockPos pos, Direction d, Player player) {
        var property = SIDES.get(d);
        PipeSide current = state.getValue(property);
        BlockPos next = pos.relative(d);
        BlockState other = level.getBlockState(next);
        boolean pipe = other.getBlock() instanceof PipeBlock;
        PipeSide otherSide = pipe ? other.getValue(SIDES.get(d.getOpposite())) : null;
        if (pipe && otherSide == PipeSide.EXTRACT && current != PipeSide.EXTRACT) {
            say(player, "The other pipe extracts on that face; wrench that face first");
            return;
        }
        PipeSide wanted = switch (current) {
            case LINK -> pipe ? PipeSide.OFF : PipeSide.EXTRACT;
            case EXTRACT -> PipeSide.OFF;
            case OFF, NONE -> PipeSide.LINK;
        };
        if (current == PipeSide.NONE && !pipe && !machineAt(level, next, d.getOpposite())) {
            say(player, "Nothing to connect to on that side");
            return;
        }
        if (current == PipeSide.NONE && pipe
                && !kind.joins(((PipeBlock) other.getBlock()).kind)) {
            say(player, "Those pipes do not join (use a Universal Pipe)");
            return;
        }
        if (current == PipeSide.EXTRACT
                && level.getBlockEntity(pos) instanceof PipeExtractorBlockEntity be) {
            boolean reset = be.eject(d, player);
            if (reset) say(player, "Upgrade returned, settings reset");
        }
        level.setBlock(pos, state.setValue(property, wanted), Block.UPDATE_ALL);
        PipeNetwork.changed(level, pos);
        if (pipe && otherSide != PipeSide.EXTRACT) {
            // Keep both ends of a pipe-to-pipe joint in the same state.
            // EXTRACT on the far end (both faces extracting) is left
            // exactly as its owner set it.
            level.setBlock(next, other.setValue(SIDES.get(d.getOpposite()),
                wanted == PipeSide.OFF ? PipeSide.OFF : PipeSide.LINK), Block.UPDATE_ALL);
            PipeNetwork.changed(level, next);
        }
        refresh(level.getBlockState(pos), level, pos);
        if (pipe) refresh(level.getBlockState(next), level, next);
        retainOrRemove(level, pos);
        if (pipe) retainOrRemove(level, next);
        say(player, switch (wanted) {
            case EXTRACT -> "Extracting";
            case OFF -> "Disconnected";
            default -> "Connected";
        });
    }

    /**
     * Drop the block entity only when it holds nothing: no upgrade,
     * default settings, empty filter, nothing held. Otherwise it
     * stays (without ticking) so settings survive and no upgrade is
     * ever trapped unreachable.
     */
    private static void retainOrRemove(Level level, BlockPos pos) {
        if (extracts(level.getBlockState(pos))) return;
        if (level.getBlockEntity(pos) instanceof PipeExtractorBlockEntity be
                && be.isEmpty())
            level.removeBlockEntity(pos);
    }

    // ---- block entity: created while extracting, kept while it holds anything ----

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return extracts(state) ? new PipeExtractorBlockEntity(pos, state) : null;
    }

    @SuppressWarnings("unchecked")
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != PipeRegistry.EXTRACTOR_BE.get() || !extracts(state))
            return null;
        return (l, p, s, be) -> ((PipeExtractorBlockEntity) be).tick(l, p, s);
    }
}
