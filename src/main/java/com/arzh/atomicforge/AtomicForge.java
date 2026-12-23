package com.arzh.atomicforge;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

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
    public static final DeferredRegister<FluidType> FLUID_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, ID);
    public static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, ID);

    // Temperatures in Kelvin: cold 4C=277, ice -15C=258, scalding 85C=358. Vanilla water is 20C.
    public static final DeferredHolder<FluidType, FluidType> COLD_WATER_TYPE = FLUID_TYPES.register(
            "cold_water", () -> new FluidType(FluidType.Properties.create()
                    .descriptionId("fluid.atomicforge.cold_water").density(1000).viscosity(1000).temperature(277)));
    public static final DeferredHolder<FluidType, FluidType> ICE_WATER_TYPE = FLUID_TYPES.register(
            "ice_water", () -> new FluidType(FluidType.Properties.create()
                    .descriptionId("fluid.atomicforge.ice_water").density(1000).viscosity(1200).temperature(258)));
    public static final DeferredHolder<FluidType, FluidType> SCALDING_WATER_TYPE = FLUID_TYPES.register(
            "scalding_water", () -> new FluidType(FluidType.Properties.create()
                    .descriptionId("fluid.atomicforge.scalding_water").density(950).viscosity(700).temperature(358)));

    // One shared Properties per fluid for Source + Flowing (canonical NeoForge
    // pattern). BaseFlowingFluid.Flowing defines LEVEL + FALLING state
    // properties; Source is the still state. Suppliers are lazy, so the
    // holder fields below are read only after registration completes.
    private static final BaseFlowingFluid.Properties COLD_PROPS = new BaseFlowingFluid.Properties(
            COLD_WATER_TYPE, () -> AtomicForge.COLD_WATER.get(), () -> AtomicForge.COLD_WATER_FLOWING.get())
            .bucket(() -> AtomicForge.COLD_WATER_BUCKET.get()).block(() -> AtomicForge.COLD_WATER_BLOCK.get())
            .slopeFindDistance(4).levelDecreasePerBlock(1).tickRate(5).explosionResistance(100f);
    private static final BaseFlowingFluid.Properties ICE_PROPS = new BaseFlowingFluid.Properties(
            ICE_WATER_TYPE, () -> AtomicForge.ICE_WATER.get(), () -> AtomicForge.ICE_WATER_FLOWING.get())
            .bucket(() -> AtomicForge.ICE_WATER_BUCKET.get()).block(() -> AtomicForge.ICE_WATER_BLOCK.get())
            .slopeFindDistance(4).levelDecreasePerBlock(1).tickRate(5).explosionResistance(100f);
    private static final BaseFlowingFluid.Properties SCALDING_PROPS = new BaseFlowingFluid.Properties(
            SCALDING_WATER_TYPE, () -> AtomicForge.SCALDING_WATER.get(), () -> AtomicForge.SCALDING_WATER_FLOWING.get())
            .bucket(() -> AtomicForge.SCALDING_WATER_BUCKET.get()).block(() -> AtomicForge.SCALDING_WATER_BLOCK.get())
            .slopeFindDistance(4).levelDecreasePerBlock(1).tickRate(5).explosionResistance(100f);

    public static final DeferredHolder<Fluid, BaseFlowingFluid.Source> COLD_WATER =
            FLUIDS.register("cold_water", () -> new BaseFlowingFluid.Source(COLD_PROPS));
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> COLD_WATER_FLOWING =
            FLUIDS.register("flowing_cold_water", () -> new BaseFlowingFluid.Flowing(COLD_PROPS));
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Source> ICE_WATER =
            FLUIDS.register("ice_water", () -> new BaseFlowingFluid.Source(ICE_PROPS));
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> ICE_WATER_FLOWING =
            FLUIDS.register("flowing_ice_water", () -> new BaseFlowingFluid.Flowing(ICE_PROPS));
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Source> SCALDING_WATER =
            FLUIDS.register("scalding_water", () -> new BaseFlowingFluid.Source(SCALDING_PROPS));
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> SCALDING_WATER_FLOWING =
            FLUIDS.register("flowing_scalding_water", () -> new BaseFlowingFluid.Flowing(SCALDING_PROPS));

    // Steam is a real fluid (no block, no bucket) so fluid pipes from
    // Pipez / Mekanism can move it between boiler, pipes and machines.
    // Machines store it as an int and expose it through the fluid
    // capability as this fluid.
    public static final DeferredHolder<FluidType, FluidType> STEAM_TYPE = FLUID_TYPES.register(
            "steam", () -> new FluidType(FluidType.Properties.create()
                    .descriptionId("fluid.atomicforge.steam").density(-100).viscosity(200).temperature(373)));
    private static final BaseFlowingFluid.Properties STEAM_PROPS = new BaseFlowingFluid.Properties(
            STEAM_TYPE, () -> AtomicForge.STEAM.get(), () -> AtomicForge.STEAM_FLOWING.get())
            .slopeFindDistance(4).levelDecreasePerBlock(1).tickRate(5).explosionResistance(100f);
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Source> STEAM =
            FLUIDS.register("steam", () -> new BaseFlowingFluid.Source(STEAM_PROPS));
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> STEAM_FLOWING =
            FLUIDS.register("flowing_steam", () -> new BaseFlowingFluid.Flowing(STEAM_PROPS));

    private static BlockBehaviour.Properties machineProps() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(3.5f, 6.0f)
                .sound(SoundType.METAL)
                .requiresCorrectToolForDrops()
                .noOcclusion();
    }

    private static BlockBehaviour.Properties fluidProps() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.WATER)
                .replaceable()
                .noCollission()
                .strength(100.0f)
                .pushReaction(PushReaction.DESTROY)
                .noLootTable()
                .liquid();
    }

    public static final DeferredBlock<LiquidBlock> COLD_WATER_BLOCK =
            BLOCKS.register("cold_water", () -> new LiquidBlock((FlowingFluid) COLD_WATER.get(), fluidProps()));
    public static final DeferredBlock<LiquidBlock> ICE_WATER_BLOCK =
            BLOCKS.register("ice_water", () -> new LiquidBlock((FlowingFluid) ICE_WATER.get(), fluidProps()));
    public static final DeferredBlock<LiquidBlock> SCALDING_WATER_BLOCK =
            BLOCKS.register("scalding_water", () -> new LiquidBlock((FlowingFluid) SCALDING_WATER.get(), fluidProps()));

    public static final DeferredBlock<MachineBlock> STEAM_BOILER =
            BLOCKS.register("steam_boiler", () -> new MachineBlock(machineProps(), MachineKind.BOILER));
    public static final DeferredBlock<MachineBlock> STEAM_PIPE =
            BLOCKS.register("steam_pipe", () -> new MachineBlock(machineProps().strength(2.0f), MachineKind.PIPE));
    public static final DeferredBlock<MachineBlock> ACCELERATOR_CONTROLLER =
            BLOCKS.register("accelerator_controller", () -> new MachineBlock(machineProps(), MachineKind.CONTROLLER));
    public static final DeferredBlock<CoilBlock> ACCELERATOR_COIL =
            BLOCKS.register("accelerator_coil", () -> new CoilBlock(machineProps()
                    .lightLevel(state -> state.getValue(CoilBlock.FORMED) ? 9 : 0)));
    public static final DeferredBlock<CoreBlock> ACCELERATOR_CORE =
            BLOCKS.register("accelerator_core", () -> new CoreBlock(machineProps()
                    .lightLevel(state -> state.getValue(CoreBlock.FORMED) ? 15 : 4)));
    public static final DeferredBlock<MachineBlock> CHILLER =
            BLOCKS.register("chiller", () -> new MachineBlock(machineProps(), MachineKind.CHILLER));
    public static final DeferredBlock<MachineBlock> WASTE_BIN =
            BLOCKS.register("waste_bin", () -> new MachineBlock(machineProps(), MachineKind.WASTE_BIN));
    public static final DeferredBlock<MachineBlock> INPUT_PORT =
            BLOCKS.register("input_port", () -> new MachineBlock(machineProps(), MachineKind.INPUT_PORT));
    public static final DeferredBlock<MachineBlock> OUTPUT_PORT =
            BLOCKS.register("output_port", () -> new MachineBlock(machineProps(), MachineKind.OUTPUT_PORT));
    public static final DeferredBlock<MachineBlock> CRUSHER =
            BLOCKS.register("crusher", () -> new MachineBlock(machineProps(), MachineKind.CRUSHER));
    public static final DeferredBlock<MachineBlock> COOLING_TANK =
            BLOCKS.register("cooling_tank", () -> new MachineBlock(machineProps(), MachineKind.COOLING_TANK));
    public static final DeferredBlock<MachineBlock> FLUID_OUTPUT_PORT =
            BLOCKS.register("fluid_output_port", () -> new MachineBlock(machineProps(), MachineKind.FLUID_OUTPUT_PORT));
    public static final DeferredBlock<MachineBlock> WATER_PUMP =
            BLOCKS.register("water_pump", () -> new MachineBlock(machineProps(), MachineKind.WATER_PUMP));
    public static final DeferredBlock<MachineBlock> HEAT_GENERATOR =
            BLOCKS.register("heat_generator", () -> new MachineBlock(machineProps(), MachineKind.HEAT_GENERATOR));
    public static final DeferredBlock<MachineBlock> FE_CABLE =
            BLOCKS.register("fe_cable", () -> new MachineBlock(machineProps().strength(2.0f), MachineKind.FE_CABLE));

    public static final DeferredItem<BlockItem> STEAM_BOILER_ITEM = ITEMS.registerSimpleBlockItem(STEAM_BOILER);
    public static final DeferredItem<BlockItem> STEAM_PIPE_ITEM = ITEMS.registerSimpleBlockItem(STEAM_PIPE);
    public static final DeferredItem<BlockItem> CONTROLLER_ITEM = ITEMS.registerSimpleBlockItem(ACCELERATOR_CONTROLLER);
    public static final DeferredItem<BlockItem> COIL_ITEM = ITEMS.registerSimpleBlockItem(ACCELERATOR_COIL);
    public static final DeferredItem<BlockItem> CORE_ITEM = ITEMS.registerSimpleBlockItem(ACCELERATOR_CORE);
    public static final DeferredItem<BlockItem> CHILLER_ITEM = ITEMS.registerSimpleBlockItem(CHILLER);
    public static final DeferredItem<BlockItem> WASTE_BIN_ITEM = ITEMS.registerSimpleBlockItem(WASTE_BIN);
    public static final DeferredItem<BlockItem> INPUT_PORT_ITEM = ITEMS.registerSimpleBlockItem(INPUT_PORT);
    public static final DeferredItem<BlockItem> OUTPUT_PORT_ITEM = ITEMS.registerSimpleBlockItem(OUTPUT_PORT);
    public static final DeferredItem<BlockItem> CRUSHER_ITEM = ITEMS.registerSimpleBlockItem(CRUSHER);
    public static final DeferredItem<BlockItem> COOLING_TANK_ITEM = ITEMS.registerSimpleBlockItem(COOLING_TANK);
    public static final DeferredItem<BlockItem> FLUID_OUTPUT_PORT_ITEM = ITEMS.registerSimpleBlockItem(FLUID_OUTPUT_PORT);
    public static final DeferredItem<BlockItem> WATER_PUMP_ITEM = ITEMS.registerSimpleBlockItem(WATER_PUMP);
    public static final DeferredItem<BlockItem> HEAT_GENERATOR_ITEM = ITEMS.registerSimpleBlockItem(HEAT_GENERATOR);
    public static final DeferredItem<BlockItem> FE_CABLE_ITEM = ITEMS.registerSimpleBlockItem(FE_CABLE);

    public static final DeferredItem<WrenchItem> WRENCH =
            ITEMS.register("wrench", () -> new WrenchItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> RADIOACTIVE_WASTE =
            ITEMS.registerSimpleItem("radioactive_waste");
    public static final DeferredItem<Item> CRUSHED_ICE =
            ITEMS.registerSimpleItem("crushed_ice");
    public static final DeferredItem<Item> TANK_UPGRADE =
            ITEMS.registerSimpleItem("tank_upgrade");
    public static final DeferredItem<BucketItem> COLD_WATER_BUCKET =
            ITEMS.register("cold_water_bucket", () -> new BucketItem(COLD_WATER.get(),
                    new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET)));
    public static final DeferredItem<BucketItem> ICE_WATER_BUCKET =
            ITEMS.register("ice_water_bucket", () -> new BucketItem(ICE_WATER.get(),
                    new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET)));
    public static final DeferredItem<BucketItem> SCALDING_WATER_BUCKET =
            ITEMS.register("scalding_water_bucket", () -> new BucketItem(SCALDING_WATER.get(),
                    new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET)));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MachineBlockEntity>> MACHINE_BE =
            BLOCK_ENTITIES.register("machine", () -> BlockEntityType.Builder.of(
                    MachineBlockEntity::new,
                    STEAM_BOILER.get(), STEAM_PIPE.get(), ACCELERATOR_CONTROLLER.get(),
                    CHILLER.get(), WASTE_BIN.get(), INPUT_PORT.get(), OUTPUT_PORT.get(),
                    CRUSHER.get(), COOLING_TANK.get(), FLUID_OUTPUT_PORT.get(), WATER_PUMP.get(),
                    HEAT_GENERATOR.get(), FE_CABLE.get()).build(null));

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
        FLUID_TYPES.register(modBus);
        FLUIDS.register(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        TABS.register(modBus);
        modBus.addListener(this::registerCapabilities);
    }

    private void registerCapabilities(RegisterCapabilitiesEvent event) {
        // Only blocks that actually have the capability get it, and the
        // wrench side config is honoured: a machine set to "north only"
        // does not connect to pipes on other sides.
        event.registerBlock(Capabilities.ItemHandler.BLOCK,
                (level, pos, state, be, side) ->
                        be instanceof MachineBlockEntity machine
                                && machine.capabilitySideAllowed(side)
                                ? machine.itemHandler() : null,
                STEAM_BOILER.get(), ACCELERATOR_CONTROLLER.get(), CHILLER.get(),
                WASTE_BIN.get(), INPUT_PORT.get(), OUTPUT_PORT.get(),
                CRUSHER.get(), COOLING_TANK.get(), FLUID_OUTPUT_PORT.get(), WATER_PUMP.get(),
                HEAT_GENERATOR.get());
        event.registerBlock(Capabilities.FluidHandler.BLOCK,
                (level, pos, state, be, side) ->
                        be instanceof MachineBlockEntity machine
                                && machine.capabilitySideAllowed(side)
                                ? machine.fluidHandler() : null,
                STEAM_BOILER.get(), STEAM_PIPE.get(), ACCELERATOR_CONTROLLER.get(), CHILLER.get(),
                INPUT_PORT.get(), OUTPUT_PORT.get(),
                COOLING_TANK.get(), FLUID_OUTPUT_PORT.get(), WATER_PUMP.get());
        event.registerBlock(Capabilities.EnergyStorage.BLOCK,
                (level, pos, state, be, side) ->
                        be instanceof MachineBlockEntity machine
                                && machine.capabilitySideAllowed(side)
                                ? machine.energyHandler() : null,
                WATER_PUMP.get(), HEAT_GENERATOR.get(), FE_CABLE.get());
    }
}
