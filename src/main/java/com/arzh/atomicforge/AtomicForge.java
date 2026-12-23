package com.arzh.atomicforge;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(AtomicForge.ID)
public class AtomicForge {
    public static final String ID = "atomicforge";

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    private static BlockBehaviour.Properties machineProps() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(3.5f, 6.0f)
                .sound(SoundType.METAL)
                .requiresCorrectToolForDrops()
                .noOcclusion();
    }

    public static final DeferredBlock<MachineBlock> STEAM_BOILER =
            BLOCKS.register("steam_boiler", () -> new MachineBlock(machineProps(), MachineKind.BOILER));
    public static final DeferredBlock<MachineBlock> STEAM_PIPE =
            BLOCKS.register("steam_pipe", () -> new MachineBlock(machineProps().strength(2.0f), MachineKind.PIPE));
    public static final DeferredBlock<MachineBlock> ACCELERATOR_CONTROLLER =
            BLOCKS.register("accelerator_controller", () -> new MachineBlock(machineProps(), MachineKind.CONTROLLER));
    public static final DeferredBlock<Block> ACCELERATOR_COIL =
            BLOCKS.register("accelerator_coil", () -> new CoilBlock(machineProps()));
    public static final DeferredBlock<MachineBlock> CHILLER =
            BLOCKS.register("chiller", () -> new MachineBlock(machineProps(), MachineKind.CHILLER));
    public static final DeferredBlock<MachineBlock> WASTE_BIN =
            BLOCKS.register("waste_bin", () -> new MachineBlock(machineProps(), MachineKind.WASTE_BIN));
    public static final DeferredBlock<MachineBlock> INPUT_PORT =
            BLOCKS.register("input_port", () -> new MachineBlock(machineProps(), MachineKind.INPUT_PORT));
    public static final DeferredBlock<MachineBlock> OUTPUT_PORT =
            BLOCKS.register("output_port", () -> new MachineBlock(machineProps(), MachineKind.OUTPUT_PORT));

    public static final DeferredItem<BlockItem> STEAM_BOILER_ITEM = ITEMS.registerSimpleBlockItem(STEAM_BOILER);
    public static final DeferredItem<BlockItem> STEAM_PIPE_ITEM = ITEMS.registerSimpleBlockItem(STEAM_PIPE);
    public static final DeferredItem<BlockItem> CONTROLLER_ITEM = ITEMS.registerSimpleBlockItem(ACCELERATOR_CONTROLLER);
    public static final DeferredItem<BlockItem> COIL_ITEM = ITEMS.registerSimpleBlockItem(ACCELERATOR_COIL);
    public static final DeferredItem<BlockItem> CHILLER_ITEM = ITEMS.registerSimpleBlockItem(CHILLER);
    public static final DeferredItem<BlockItem> WASTE_BIN_ITEM = ITEMS.registerSimpleBlockItem(WASTE_BIN);
    public static final DeferredItem<BlockItem> INPUT_PORT_ITEM = ITEMS.registerSimpleBlockItem(INPUT_PORT);
    public static final DeferredItem<BlockItem> OUTPUT_PORT_ITEM = ITEMS.registerSimpleBlockItem(OUTPUT_PORT);

    public static final DeferredItem<WrenchItem> WRENCH =
            ITEMS.register("wrench", () -> new WrenchItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> RADIOACTIVE_WASTE =
            ITEMS.registerSimpleItem("radioactive_waste");
    public static final DeferredItem<Item> COLD_WATER_BUCKET =
            ITEMS.register("cold_water_bucket", () -> new Item(new Item.Properties().stacksTo(1)));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MachineBlockEntity>> MACHINE_BE =
            BLOCK_ENTITIES.register("machine", () -> BlockEntityType.Builder.of(
                    MachineBlockEntity::new,
                    STEAM_BOILER.get(), STEAM_PIPE.get(), ACCELERATOR_CONTROLLER.get(),
                    CHILLER.get(), WASTE_BIN.get(), INPUT_PORT.get(), OUTPUT_PORT.get()).build(null));

    public static final DeferredHolder<MenuType<?>, MenuType<MachineMenu>> MACHINE_MENU =
            MENUS.register("machine", () -> IMenuTypeExtension.create(
                    (id, inv, buf) -> new MachineMenu(id, inv, buf.readBlockPos())));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB =
            TABS.register("main", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.atomicforge"))
                    .icon(() -> new ItemStack(CONTROLLER_ITEM.get()))
                    .displayItems((params, output) -> ITEMS.getEntries()
                            .forEach(entry -> output.accept(entry.get())))
                    .build());

    public AtomicForge(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        TABS.register(modBus);
        modBus.addListener(this::registerCapabilities);
    }

    private void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlock(Capabilities.ItemHandler.BLOCK,
                (level, pos, state, be, side) ->
                        be instanceof MachineBlockEntity machine ? machine.itemHandler() : null,
                STEAM_BOILER.get(), ACCELERATOR_CONTROLLER.get(), CHILLER.get(),
                WASTE_BIN.get(), INPUT_PORT.get(), OUTPUT_PORT.get());
    }
}
