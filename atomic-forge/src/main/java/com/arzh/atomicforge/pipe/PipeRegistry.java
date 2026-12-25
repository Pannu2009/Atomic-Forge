package com.arzh.atomicforge.pipe;

import com.arzh.atomicforge.AtomicForge;
import com.arzh.atomicforge.registry.ModRegistries;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.core.Direction;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Everything the pipes register. AtomicForge only calls register(). */
public final class PipeRegistry {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(AtomicForge.ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(AtomicForge.ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, AtomicForge.ID);
    private static final DeferredRegister<MenuType<?>> MENUS =
        DeferredRegister.create(Registries.MENU, AtomicForge.ID);

    private static final List<DeferredItem<? extends Item>> ALL = new ArrayList<>();
    private static final Map<PipeTier, DeferredItem<PipeUpgradeItem>> UPGRADES =
        new EnumMap<>(PipeTier.class);

    public static final DeferredBlock<PipeBlock> ITEM_PIPE = pipe("item_pipe", PipeLogic.Kind.ITEM);
    public static final DeferredBlock<PipeBlock> FLUID_PIPE = pipe("fluid_pipe", PipeLogic.Kind.FLUID);
    public static final DeferredBlock<PipeBlock> ENERGY_PIPE = pipe("energy_pipe", PipeLogic.Kind.ENERGY);
    public static final DeferredBlock<PipeBlock> UNIVERSAL_PIPE =
        pipe("universal_pipe", PipeLogic.Kind.UNIVERSAL);

    static {
        ALL.add(ITEMS.register("pipe_wrench",
            () -> new PipeWrenchItem(new Item.Properties().stacksTo(1))));
        for (PipeTier tier : PipeTier.values()) {
            if (tier == PipeTier.NONE) continue;
            DeferredItem<PipeUpgradeItem> item = ITEMS.register(
                tier.name().toLowerCase(Locale.ROOT) + "_pipe_upgrade",
                () -> new PipeUpgradeItem(tier, new Item.Properties()));
            UPGRADES.put(tier, item);
            ALL.add(item);
        }
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PipeExtractorBlockEntity>>
        EXTRACTOR_BE = BLOCK_ENTITIES.register("pipe_extractor", () -> BlockEntityType.Builder.of(
            PipeExtractorBlockEntity::new, ITEM_PIPE.get(), FLUID_PIPE.get(),
            ENERGY_PIPE.get(), UNIVERSAL_PIPE.get()).build(null));

    public static final DeferredHolder<MenuType<?>, MenuType<PipeMenu>>
        PIPE_MENU = MENUS.register("pipe", () -> IMenuTypeExtension.create(
            (id, inv, buf) -> new PipeMenu(id, inv, buf.readBlockPos(),
                Direction.values()[Math.max(0, Math.min(
                    Direction.values().length - 1, buf.readVarInt()))])));

    private static DeferredBlock<PipeBlock> pipe(String name, PipeLogic.Kind kind) {
        DeferredBlock<PipeBlock> block = BLOCKS.register(name, () -> new PipeBlock(kind,
            BlockBehaviour.Properties.of().strength(1.5f, 6f).sound(SoundType.METAL).noOcclusion()));
        DeferredItem<BlockItem> item = ITEMS.registerSimpleBlockItem(block);
        ALL.add(item);
        return block;
    }

    static ItemStack upgradeStack(PipeTier tier) {
        var item = UPGRADES.get(tier);
        return item == null ? ItemStack.EMPTY : new ItemStack(item.get());
    }

    public static void register(IEventBus bus, ModContainer container) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        MENUS.register(bus);
        container.registerConfig(ModConfig.Type.SERVER, PipeConfig.SPEC,
            "atomicforge-pipes-server.toml");
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey().equals(ModRegistries.TAB.getKey()))
                ALL.forEach(item -> e.accept(item.get()));
        });
    }

    private PipeRegistry() {}
}
