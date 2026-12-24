package com.arzh.atomicforge.registry;
import com.arzh.atomicforge.AtomicForge;
import com.arzh.atomicforge.block.AcceleratorComponentBlock;
import com.arzh.atomicforge.block.AcceleratorControllerBlock;
import com.arzh.atomicforge.block.AtomicGlassBlock;
import com.arzh.atomicforge.block.CreativeEnergyInjectorBlock;
import com.arzh.atomicforge.blockentity.AcceleratorComponentBlockEntity;
import com.arzh.atomicforge.blockentity.AcceleratorControllerBlockEntity;
import com.arzh.atomicforge.blockentity.CreativeEnergyInjectorBlockEntity;
import com.arzh.atomicforge.menu.AcceleratorMenu;
import com.arzh.atomicforge.item.AcceleratorBlueprintItem;
import com.arzh.atomicforge.item.UpgradeItem;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;
import com.arzh.atomicforge.registry.Phase7Registries;
import com.arzh.atomicforge.fluid.ThermalFluids;
import com.arzh.atomicforge.recipe.TransmutationRecipe;
import com.arzh.atomicforge.multiblock.ComponentKind;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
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
    public static final DeferredRegister<MenuType<?>> MENUS =
        DeferredRegister.create(Registries.MENU, AtomicForge.ID);
    public static final DeferredRegister<CreativeModeTab> TABS =
        DeferredRegister.create(Registries.CREATIVE_MODE_TAB, AtomicForge.ID);
    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES =
        DeferredRegister.create(Registries.RECIPE_TYPE, AtomicForge.ID);
    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
        DeferredRegister.createDataComponents(AtomicForge.ID);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> BLUEPRINT_SIZE =
        DATA_COMPONENTS.registerComponentType("blueprint_size",
            b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
        DeferredRegister.create(Registries.RECIPE_SERIALIZER, AtomicForge.ID);
    public static final DeferredHolder<RecipeType<?>, RecipeType<TransmutationRecipe>>
        TRANSMUTATION_TYPE = RECIPE_TYPES.register("transmutation",
            () -> RecipeType.simple(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                    AtomicForge.ID, "transmutation")));
    public static final DeferredHolder<RecipeSerializer<?>,
        TransmutationRecipe.Serializer> TRANSMUTATION_SERIALIZER =
        RECIPE_SERIALIZERS.register("transmutation", TransmutationRecipe.Serializer::new);
    private static BlockBehaviour.Properties props() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
            .strength(3.5f, 6f).sound(SoundType.METAL).requiresCorrectToolForDrops();
    }
    public static final DeferredBlock<AcceleratorControllerBlock> CONTROLLER =
        BLOCKS.register("accelerator_controller",
            () -> new AcceleratorControllerBlock(props().lightLevel(s ->
                s.getValue(AcceleratorControllerBlock.FORMED) ? 7 : 0)));
    private static DeferredBlock<AcceleratorComponentBlock> component(
            String name, ComponentKind kind, int formedLight) {
        return BLOCKS.register(name, () -> new AcceleratorComponentBlock(kind,
            props().lightLevel(s ->
                s.getValue(AcceleratorComponentBlock.FORMED) ? formedLight : 0)));
    }
    public static final DeferredBlock<AcceleratorComponentBlock> COIL =
        component("accelerator_coil", ComponentKind.COIL, 9);
    public static final DeferredBlock<AcceleratorComponentBlock> STRUCTURAL_FRAME =
        component("structural_frame", ComponentKind.FRAME, 3);
    public static final DeferredBlock<AcceleratorComponentBlock> ENERGY_PORT =
        component("energy_port", ComponentKind.ENERGY_PORT, 5);
    public static final DeferredBlock<AcceleratorComponentBlock> ITEM_INPUT_PORT =
        component("item_input_port", ComponentKind.ITEM_INPUT_PORT, 5);
    public static final DeferredBlock<AcceleratorComponentBlock> ITEM_OUTPUT_PORT =
        component("item_output_port", ComponentKind.ITEM_OUTPUT_PORT, 5);
    public static final DeferredBlock<AcceleratorComponentBlock> FLUID_INPUT_PORT =
        component("fluid_input_port", ComponentKind.FLUID_INPUT_PORT, 5);
    public static final DeferredBlock<AcceleratorComponentBlock> FLUID_OUTPUT_PORT =
        component("fluid_output_port", ComponentKind.FLUID_OUTPUT_PORT, 5);
    public static final DeferredBlock<CreativeEnergyInjectorBlock> CREATIVE_ENERGY_INJECTOR =
        BLOCKS.register("creative_energy_injector",
            () -> new CreativeEnergyInjectorBlock(props()
                .lightLevel(s -> s.getValue(CreativeEnergyInjectorBlock.ACTIVE) ? 9 : 0)));
    public static final DeferredBlock<AtomicGlassBlock> ATOMIC_GLASS =
        BLOCKS.register("atomic_glass", () -> new AtomicGlassBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY)
                .strength(0.3f).sound(SoundType.GLASS).noOcclusion()
                .isValidSpawn((s, l, p, e) -> false)
                .isRedstoneConductor((s, l, p) -> false)
                .isSuffocating((s, l, p) -> false)
                .isViewBlocking((s, l, p) -> false)));
    public static final DeferredItem<BlockItem> ATOMIC_GLASS_ITEM =
        ITEMS.registerSimpleBlockItem(ATOMIC_GLASS);
    public static final DeferredItem<BlockItem> CREATIVE_ENERGY_INJECTOR_ITEM =
        ITEMS.registerSimpleBlockItem(CREATIVE_ENERGY_INJECTOR);
    public static final DeferredItem<AcceleratorBlueprintItem> BLUEPRINT =
        ITEMS.register("blueprint", () -> new AcceleratorBlueprintItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<UpgradeItem> SPEED_UPGRADE =
        ITEMS.register("speed_upgrade", () -> new UpgradeItem(UpgradeItem.Kind.SPEED, new Item.Properties()));
    public static final DeferredItem<UpgradeItem> EFFICIENCY_UPGRADE =
        ITEMS.register("efficiency_upgrade", () -> new UpgradeItem(UpgradeItem.Kind.EFFICIENCY, new Item.Properties()));
    public static final DeferredItem<UpgradeItem> COOLANT_UPGRADE =
        ITEMS.register("coolant_upgrade", () -> new UpgradeItem(UpgradeItem.Kind.COOLANT, new Item.Properties()));
    public static final DeferredItem<Item> DIAMOND_FRAGMENT =
        ITEMS.registerSimpleItem("diamond_fragment");
    public static final DeferredItem<BlockItem> CONTROLLER_ITEM =
        ITEMS.registerSimpleBlockItem(CONTROLLER);
    public static final DeferredItem<BlockItem> COIL_ITEM =
        ITEMS.registerSimpleBlockItem(COIL);
    public static final DeferredItem<BlockItem> STRUCTURAL_FRAME_ITEM =
        ITEMS.registerSimpleBlockItem(STRUCTURAL_FRAME);
    public static final DeferredItem<BlockItem> ENERGY_PORT_ITEM =
        ITEMS.registerSimpleBlockItem(ENERGY_PORT);
    public static final DeferredItem<BlockItem> ITEM_INPUT_PORT_ITEM =
        ITEMS.registerSimpleBlockItem(ITEM_INPUT_PORT);
    public static final DeferredItem<BlockItem> ITEM_OUTPUT_PORT_ITEM =
        ITEMS.registerSimpleBlockItem(ITEM_OUTPUT_PORT);
    public static final DeferredItem<BlockItem> FLUID_INPUT_PORT_ITEM =
        ITEMS.registerSimpleBlockItem(FLUID_INPUT_PORT);
    public static final DeferredItem<BlockItem> FLUID_OUTPUT_PORT_ITEM =
        ITEMS.registerSimpleBlockItem(FLUID_OUTPUT_PORT);
    public static final DeferredHolder<BlockEntityType<?>,
        BlockEntityType<AcceleratorControllerBlockEntity>> CONTROLLER_BE =
        BLOCK_ENTITIES.register("accelerator_controller", () ->
            BlockEntityType.Builder.of(AcceleratorControllerBlockEntity::new,
                CONTROLLER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>,
        BlockEntityType<AcceleratorComponentBlockEntity>> COMPONENT_BE =
        BLOCK_ENTITIES.register("accelerator_component", () ->
            BlockEntityType.Builder.of(AcceleratorComponentBlockEntity::new,
                COIL.get(), STRUCTURAL_FRAME.get(), ENERGY_PORT.get(),
                ITEM_INPUT_PORT.get(), ITEM_OUTPUT_PORT.get(),
                FLUID_INPUT_PORT.get(), FLUID_OUTPUT_PORT.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>,
        BlockEntityType<CreativeEnergyInjectorBlockEntity>> INJECTOR_BE =
        BLOCK_ENTITIES.register("creative_energy_injector", () ->
            BlockEntityType.Builder.of(CreativeEnergyInjectorBlockEntity::new,
                CREATIVE_ENERGY_INJECTOR.get()).build(null));
    public static final DeferredHolder<MenuType<?>, MenuType<AcceleratorMenu>>
        ACCELERATOR_MENU = MENUS.register("accelerator", () ->
            IMenuTypeExtension.create((id, inv, buf) ->
                new AcceleratorMenu(id, inv, buf.readBlockPos())));
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB =
        TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.atomicforge"))
            .icon(() -> new ItemStack(CONTROLLER_ITEM.get()))
            .displayItems((p, out) -> {
                out.accept(CONTROLLER_ITEM.get());
                out.accept(COIL_ITEM.get());
                out.accept(STRUCTURAL_FRAME_ITEM.get());
                out.accept(ENERGY_PORT_ITEM.get());
                out.accept(ITEM_INPUT_PORT_ITEM.get());
                out.accept(ITEM_OUTPUT_PORT_ITEM.get());
                out.accept(FLUID_INPUT_PORT_ITEM.get());
                out.accept(FLUID_OUTPUT_PORT_ITEM.get()); out.accept(ATOMIC_GLASS_ITEM.get());
                out.accept(CREATIVE_ENERGY_INJECTOR_ITEM.get());
                out.accept(DIAMOND_FRAGMENT.get()); out.accept(BLUEPRINT.get());
                out.accept(SPEED_UPGRADE.get()); out.accept(EFFICIENCY_UPGRADE.get()); out.accept(COOLANT_UPGRADE.get());
                out.accept(Phase7Registries.CHILLER_ITEM.get()); out.accept(Phase7Registries.COOLING_TANK_ITEM.get());
                out.accept(Phase7Registries.ICE_CRUSHER_ITEM.get()); out.accept(Phase7Registries.BOILER_ITEM.get());
                out.accept(Phase7Registries.WATER_PUMP_ITEM.get());
                out.accept(Phase7Registries.LAVA_HEAT_GENERATOR_ITEM.get());
                out.accept(ThermalFluids.CRUSHED_ICE.get()); out.accept(ThermalFluids.COLD_BUCKET.get());
                out.accept(ThermalFluids.ICE_BUCKET.get()); out.accept(ThermalFluids.SCALDING_BUCKET.get());
            }).build());
    /** Coil or any port block (non-corner perimeter requirement). */
    public static boolean isCoilOrPort(BlockState state) {
        return state.getBlock() instanceof AcceleratorComponentBlock b
            && (b.kind() == ComponentKind.COIL || b.kind().isPort());
    }
    public static void register(IEventBus bus) {
        BLOCKS.register(bus); ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus); MENUS.register(bus); TABS.register(bus);
        RECIPE_TYPES.register(bus); RECIPE_SERIALIZERS.register(bus); DATA_COMPONENTS.register(bus);
    }
    private ModRegistries() {}
}
