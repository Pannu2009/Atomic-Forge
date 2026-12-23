package com.arzh.atomicforge;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

// Atomic Wrench, real uses:
// - Right-click machine side: rotate it.
// - Right-click machine top/bottom: configure which side it works on.
// - Right-click controller / core / coil: form or un-form the ring.
// - Sneak + right-click: dismantle, contents stay stored in the item.
public class WrenchItem extends Item {
    public WrenchItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context,
                                List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Right-click side: rotate machine"));
        tooltip.add(Component.literal("Right-click top: configure side"));
        tooltip.add(Component.literal("Right-click ring: form / un-form"));
        tooltip.add(Component.literal("Sneak + right-click: dismantle (keeps contents)"));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        Player player = context.getPlayer();
        boolean atomic = state.getBlock() instanceof MachineBlock
                || state.getBlock() instanceof CoilBlock
                || state.getBlock() instanceof CoreBlock;
        if (!atomic || player == null) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;

        if (player.isShiftKeyDown()) {
            dismantle(level, pos, state, player);
            return InteractionResult.SUCCESS;
        }

        boolean ringPart = state.getBlock() instanceof CoilBlock
                || state.getBlock() instanceof CoreBlock
                || (level.getBlockEntity(pos) instanceof MachineBlockEntity m
                        && m.kind == MachineKind.CONTROLLER);
        if (ringPart) {
            MachineBlockEntity controller = findController(level, pos);
            if (controller == null) {
                message(player, "No controller beside the ring");
                return InteractionResult.SUCCESS;
            }
            int size = controller.toggleRingFormed();
            message(player, size >= 7
                    ? "Ring formed: " + size + "x" + size
                    : controller.ringManualOff
                            ? "Ring un-formed"
                            : "Ring incomplete: core centre, controller outside beside ring");
            return InteractionResult.SUCCESS;
        }

        if (level.getBlockEntity(pos) instanceof MachineBlockEntity machine) {
            Direction face = context.getClickedFace();
            if (face == Direction.UP || face == Direction.DOWN) {
                machine.cycleMode();
                message(player, "Works on: " + machine.modeName());
            } else if (state.hasProperty(MachineBlock.FACING)) {
                Direction facing = state.getValue(MachineBlock.FACING).getClockWise();
                level.setBlock(pos, state.setValue(MachineBlock.FACING, facing), 3);
                message(player, "Facing: " + facing.getName());
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    private MachineBlockEntity findController(Level level, BlockPos from) {
        if (level.getBlockEntity(from) instanceof MachineBlockEntity m
                && m.kind == MachineKind.CONTROLLER) {
            return m;
        }
        MachineBlockEntity best = null;
        double bestDist = Double.MAX_VALUE;
        int r = MachineBlockEntity.MAX_RING_SIZE + 2;
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                BlockPos pos = from.offset(x, 0, z);
                if (level.getBlockEntity(pos) instanceof MachineBlockEntity m
                        && m.kind == MachineKind.CONTROLLER) {
                    double dist = pos.distSqr(from);
                    if (dist < bestDist) {
                        bestDist = dist;
                        best = m;
                    }
                }
            }
        }
        return best;
    }

    private void dismantle(Level level, BlockPos pos, BlockState state, Player player) {
        ItemStack stack = new ItemStack(state.getBlock().asItem());
        if (level.getBlockEntity(pos) instanceof MachineBlockEntity machine) {
            CompoundTag tag = machine.saveWithFullMetadata(level.registryAccess());
            tag.remove("x");
            tag.remove("y");
            tag.remove("z");
            stack.set(DataComponents.BLOCK_ENTITY_DATA, CustomData.of(tag));
            stack.set(DataComponents.LORE, new ItemLore(List.of(
                    Component.literal("Stored contents inside"))));
            machine.dismantling = true;
        }
        level.removeBlock(pos, false);
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
        message(player, "Dismantled: " + stack.getHoverName().getString());
    }

    private void message(Player player, String text) {
        player.displayClientMessage(Component.literal(text), true);
    }
}
