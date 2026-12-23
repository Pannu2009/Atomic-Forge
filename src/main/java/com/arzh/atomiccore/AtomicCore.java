package com.arzh.atomiccore;
import com.arzh.atomiccore.example.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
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
/**
 * Atomic Core: reusable NeoForge machine/multiblock library.
 * Example blocks prove the API; other mods depend on the library
 * classes under api/, multiblock/, machine/, client/.
 */
@Mod(AtomicCore.ID)
public class AtomicCore {
    public static final String ID="atomiccore";
    public static final DeferredRegister.Blocks BLOCKS=DeferredRegister.createBlocks(ID);
    public static final DeferredRegister.Items ITEMS=DeferredRegister.createItems(ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES=
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,ID);
    public static final DeferredRegister<MenuType<?>> MENUS=DeferredRegister.create(Registries.MENU,ID);
    public static final DeferredRegister<CreativeModeTab> TABS=
        DeferredRegister.create(Registries.CREATIVE_MODE_TAB,ID);
    private static BlockBehaviour.Properties props(){
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
            .strength(3.5f,6f).sound(SoundType.METAL).requiresCorrectToolForDrops();}
    public static final DeferredBlock<Block> EXAMPLE_CONTROLLER=
        BLOCKS.register("example_controller",()->new ExampleBlocks.Controller(props()));
    public static final DeferredBlock<Block> EXAMPLE_COMPONENT=
        BLOCKS.register("example_component",()->new ExampleBlocks.Component(props()));
    public static final DeferredItem<BlockItem> EXAMPLE_CONTROLLER_ITEM=
        ITEMS.registerSimpleBlockItem(EXAMPLE_CONTROLLER);
    public static final DeferredItem<BlockItem> EXAMPLE_COMPONENT_ITEM=
        ITEMS.registerSimpleBlockItem(EXAMPLE_COMPONENT);
    public static final DeferredHolder<BlockEntityType<?>,BlockEntityType<ExampleControllerBlockEntity>>
        EXAMPLE_CONTROLLER_BE=BLOCK_ENTITIES.register("example_controller",
            ()->BlockEntityType.Builder.of(ExampleControllerBlockEntity::new,EXAMPLE_CONTROLLER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>,BlockEntityType<ExampleComponentBlockEntity>>
        EXAMPLE_COMPONENT_BE=BLOCK_ENTITIES.register("example_component",
            ()->BlockEntityType.Builder.of(ExampleComponentBlockEntity::new,EXAMPLE_COMPONENT.get()).build(null));
    public static final DeferredHolder<MenuType<?>,MenuType<ExampleMenu>> EXAMPLE_MENU=
        MENUS.register("example",()->IMenuTypeExtension.create(
            (id,inv,buf)->new ExampleMenu(id,inv,buf.readBlockPos())));
    public static final DeferredHolder<CreativeModeTab,CreativeModeTab> TAB=TABS.register("main",
        ()->CreativeModeTab.builder().title(Component.translatable("itemGroup.atomiccore"))
            .icon(()->new ItemStack(EXAMPLE_CONTROLLER_ITEM.get()))
            .displayItems((p,out)->{out.accept(EXAMPLE_CONTROLLER_ITEM.get());
                out.accept(EXAMPLE_COMPONENT_ITEM.get());}).build());
    public AtomicCore(IEventBus bus){
        BLOCKS.register(bus);ITEMS.register(bus);BLOCK_ENTITIES.register(bus);
        MENUS.register(bus);TABS.register(bus);
        bus.addListener(this::capabilities);
    }
    /** Controller exposes its shared state; components delegate to it. */
    private void capabilities(RegisterCapabilitiesEvent e){
        e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK,EXAMPLE_CONTROLLER_BE.get(),
            (be,side)->be.state.energy);
        e.registerBlockEntity(Capabilities.FluidHandler.BLOCK,EXAMPLE_CONTROLLER_BE.get(),
            (be,side)->be.state.inputTank);
        e.registerBlockEntity(Capabilities.ItemHandler.BLOCK,EXAMPLE_CONTROLLER_BE.get(),
            (be,side)->be.inventory);
        e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK,EXAMPLE_COMPONENT_BE.get(),
            (be,side)->{var c=be.controller();return c==null?null:c.state.energy;});
        e.registerBlockEntity(Capabilities.FluidHandler.BLOCK,EXAMPLE_COMPONENT_BE.get(),
            (be,side)->{var c=be.controller();return c==null?null:c.state.inputTank;});
        e.registerBlockEntity(Capabilities.ItemHandler.BLOCK,EXAMPLE_COMPONENT_BE.get(),
            (be,side)->{var c=be.controller();return c==null?null:c.inventory;});
    }
}
