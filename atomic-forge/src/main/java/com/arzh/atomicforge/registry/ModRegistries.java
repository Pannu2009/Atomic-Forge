package com.arzh.atomicforge.registry;
import com.arzh.atomicforge.AtomicForge;
import com.arzh.atomicforge.block.AcceleratorControllerBlock;
import com.arzh.atomicforge.blockentity.AcceleratorControllerBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
/** All Atomic Forge registries in one place. */
public final class ModRegistries {
    public static final DeferredRegister.Blocks BLOCKS =
        DeferredRegister.createBlocks(AtomicForge.ID);
    public static final DeferredRegister.Items ITEMS =
        DeferredRegister.createItems(AtomicForge.ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, AtomicForge.ID);
    public static final DeferredRegister<CreativeModeTab> TABS =
        DeferredRegister.create(Registries.CREATIVE_MODE_TAB, AtomicForge.ID);
    public static final DeferredBlock<AcceleratorControllerBlock> CONTROLLER =
        BLOCKS.register("accelerator_controller", () -> new AcceleratorControllerBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                .strength(3.5f, 6f).sound(SoundType.METAL).requiresCorrectToolForDrops()));
    public static final DeferredItem<BlockItem> CONTROLLER_ITEM =
        ITEMS.registerSimpleBlockItem(CONTROLLER);
    public static final DeferredHolder<BlockEntityType<?>,
        BlockEntityType<AcceleratorControllerBlockEntity>> CONTROLLER_BE =
        BLOCK_ENTITIES.register("accelerator_controller", () ->
            BlockEntityType.Builder.of(AcceleratorControllerBlockEntity::new,
                CONTROLLER.get()).build(null));
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB =
        TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.atomicforge"))
            .icon(() -> new ItemStack(CONTROLLER_ITEM.get()))
            .displayItems((p, out) -> out.accept(CONTROLLER_ITEM.get()))
            .build());
    public static void register(IEventBus bus) {
        BLOCKS.register(bus); ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus); TABS.register(bus);
    }
    private ModRegistries() {}
}
