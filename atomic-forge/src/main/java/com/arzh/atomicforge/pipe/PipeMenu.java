package com.arzh.atomicforge.pipe;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Pipe settings menu. Only the player inventory is real slots (so an
 * item can be carried onto a filter cell); every setting lives in
 * the block entity and changes only through PipeActionPayload,
 * which the server re-validates. Filter cells are ghost entries,
 * never real stacks, so nothing can be taken out of them.
 */
public class PipeMenu extends AbstractContainerMenu {
    public static final int PLAYER_X = 29, PLAYER_Y = 154;

    private final BlockPos pos;
    private final Direction initialSide;
    private final PipeExtractorBlockEntity be;
    public final PipeLogic.Kind kind;

    /** Client constructor (pos + clicked side from the open buffer). */
    public PipeMenu(int id, Inventory inv, BlockPos pos, Direction side) {
        super(PipeRegistry.PIPE_MENU.get(), id);
        this.pos = pos;
        this.initialSide = side;
        this.be = inv.player.level().getBlockEntity(pos)
            instanceof PipeExtractorBlockEntity pipe ? pipe : null;
        this.kind = kindOf(inv.player.level().getBlockState(pos));
        addPlayerSlots(inv);
    }

    /** Server constructor from the block entity. */
    public PipeMenu(int id, Inventory inv, PipeExtractorBlockEntity be,
            Direction side) {
        super(PipeRegistry.PIPE_MENU.get(), id);
        this.pos = be.getBlockPos();
        this.initialSide = side;
        this.be = be;
        this.kind = kindOf(be.getBlockState());
        addPlayerSlots(inv);
    }

    private static PipeLogic.Kind kindOf(BlockState state) {
        return state.getBlock() instanceof PipeBlock pipe
            ? pipe.kind : PipeLogic.Kind.UNIVERSAL;
    }

    private void addPlayerSlots(Inventory inv) {
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++)
                addSlot(new Slot(inv, col + row * 9 + 9,
                    PLAYER_X + col * 18, PLAYER_Y + row * 18));
        for (int col = 0; col < 9; col++)
            addSlot(new Slot(inv, col, PLAYER_X + col * 18, PLAYER_Y + 58));
    }

    public BlockPos pos() { return pos; }
    public Direction initialSide() { return initialSide; }
    public PipeExtractorBlockEntity be() { return be; }

    /** Extracting faces right now, in Direction order. */
    public java.util.List<Direction> extractSides() {
        java.util.List<Direction> out = new java.util.ArrayList<>();
        if (be == null || be.getLevel() == null) return out;
        BlockState state = be.getLevel().getBlockState(pos);
        if (!(state.getBlock() instanceof PipeBlock)) return out;
        for (Direction d : Direction.values())
            if (state.getValue(PipeBlock.SIDES.get(d)) == PipeSide.EXTRACT)
                out.add(d);
        return out;
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override public boolean stillValid(Player player) {
        return be != null && !be.isRemoved() && player.level() == be.getLevel()
            && player.level().getBlockEntity(pos) == be
            && !extractSides().isEmpty()
            && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5,
                pos.getZ() + 0.5) <= 64;
    }
}
