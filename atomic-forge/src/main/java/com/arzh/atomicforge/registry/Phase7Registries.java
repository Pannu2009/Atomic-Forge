package com.arzh.atomicforge.registry;
import com.arzh.atomicforge.AtomicForge;
import com.arzh.atomicforge.block.BoilerBlock;
import com.arzh.atomicforge.block.ChillerBlock;
import com.arzh.atomicforge.block.CoolingTankBlock;
import com.arzh.atomicforge.block.IceCrusherBlock;
import com.arzh.atomicforge.block.LavaHeatGeneratorBlock;
import com.arzh.atomicforge.block.SteamPipeBlock;
import com.arzh.atomicforge.block.WaterPumpBlock;
import com.arzh.atomicforge.block.SteamTurbineBlock;
import com.arzh.atomicforge.blockentity.BoilerBlockEntity;
import com.arzh.atomicforge.blockentity.ChillerBlockEntity;
import com.arzh.atomicforge.blockentity.CoolingTankBlockEntity;
import com.arzh.atomicforge.blockentity.IceCrusherBlockEntity;
import com.arzh.atomicforge.blockentity.LavaHeatGeneratorBlockEntity;
import com.arzh.atomicforge.blockentity.SimpleMachineBlockEntity;
import com.arzh.atomicforge.blockentity.SteamPipeBlockEntity;
import com.arzh.atomicforge.blockentity.WaterPumpBlockEntity;
import com.arzh.atomicforge.blockentity.SteamTurbineBlockEntity;
import com.arzh.atomicforge.machine.MachineKind;
import com.arzh.atomicforge.machine.Phase7Handlers;
import com.arzh.atomicforge.machine.Phase7Logic;
import com.arzh.atomicforge.machine.PortHandlers;
import com.arzh.atomicforge.menu.SimpleMachineMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
/**
 * Phase 7 machine registrations, kept in their own file so this
 * chunk does not edit ModRegistries (parallel chunks). Integration
 * is three lines: Phase7Registries.register(bus) in the mod
 * constructor, registerCapabilities(e) inside AtomicForge's
 * capability listener, and the screen registration in ClientSetup.
 * Folding these fields into ModRegistries later is mechanical.
 */
public final class Phase7Registries {
    public static final DeferredRegister.Blocks BLOCKS =
        DeferredRegister.createBlocks(AtomicForge.ID);
    public static final DeferredRegister.Items ITEMS =
        DeferredRegister.createItems(AtomicForge.ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,
            AtomicForge.ID);
    public static final DeferredRegister<MenuType<?>> MENUS =
        DeferredRegister.create(Registries.MENU, AtomicForge.ID);
    private static BlockBehaviour.Properties props() {
        // Same as ModRegistries.props(); no lightLevel because the
        // assets blockstates have no active property yet.
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
            .strength(3.5f, 6f).sound(SoundType.METAL)
            .requiresCorrectToolForDrops();
    }
    public static final DeferredBlock<ChillerBlock> CHILLER =
        BLOCKS.register("chiller", () -> new ChillerBlock(props()));
    public static final DeferredBlock<CoolingTankBlock> COOLING_TANK =
        BLOCKS.register("cooling_tank",
            () -> new CoolingTankBlock(props()));
    public static final DeferredBlock<IceCrusherBlock> ICE_CRUSHER =
        BLOCKS.register("ice_crusher", () -> new IceCrusherBlock(props()));
    public static final DeferredBlock<BoilerBlock> BOILER =
        BLOCKS.register("boiler", () -> new BoilerBlock(props()));
    public static final DeferredBlock<SteamPipeBlock> STEAM_PIPE =
        BLOCKS.register("steam_pipe", () -> new SteamPipeBlock(props()
            .strength(2.0f, 4f).noOcclusion()));
    public static final DeferredBlock<WaterPumpBlock> WATER_PUMP =
        BLOCKS.register("water_pump", () -> new WaterPumpBlock(props()));
    public static final DeferredBlock<LavaHeatGeneratorBlock>
        LAVA_HEAT_GENERATOR = BLOCKS.register("lava_heat_generator",
            () -> new LavaHeatGeneratorBlock(props()));
    public static final DeferredBlock<SteamTurbineBlock> STEAM_TURBINE =
        BLOCKS.register("steam_turbine", () -> new SteamTurbineBlock(props()));
    public static final DeferredItem<BlockItem> STEAM_TURBINE_ITEM =
        ITEMS.registerSimpleBlockItem(STEAM_TURBINE);
    public static final DeferredItem<BlockItem> CHILLER_ITEM =
        ITEMS.registerSimpleBlockItem(CHILLER);
    public static final DeferredItem<BlockItem> COOLING_TANK_ITEM =
        ITEMS.registerSimpleBlockItem(COOLING_TANK);
    public static final DeferredItem<BlockItem> ICE_CRUSHER_ITEM =
        ITEMS.registerSimpleBlockItem(ICE_CRUSHER);
    public static final DeferredItem<BlockItem> BOILER_ITEM =
        ITEMS.registerSimpleBlockItem(BOILER);
    public static final DeferredItem<BlockItem> STEAM_PIPE_ITEM =
        ITEMS.registerSimpleBlockItem(STEAM_PIPE);
    public static final DeferredItem<BlockItem> WATER_PUMP_ITEM =
        ITEMS.registerSimpleBlockItem(WATER_PUMP);
    public static final DeferredItem<BlockItem> LAVA_HEAT_GENERATOR_ITEM =
        ITEMS.registerSimpleBlockItem(LAVA_HEAT_GENERATOR);
    public static final DeferredHolder<BlockEntityType<?>,
        BlockEntityType<ChillerBlockEntity>> CHILLER_BE =
        BLOCK_ENTITIES.register("chiller", () ->
            BlockEntityType.Builder.of(ChillerBlockEntity::new,
                CHILLER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>,
        BlockEntityType<CoolingTankBlockEntity>> COOLING_TANK_BE =
        BLOCK_ENTITIES.register("cooling_tank", () ->
            BlockEntityType.Builder.of(CoolingTankBlockEntity::new,
                COOLING_TANK.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>,
        BlockEntityType<IceCrusherBlockEntity>> ICE_CRUSHER_BE =
        BLOCK_ENTITIES.register("ice_crusher", () ->
            BlockEntityType.Builder.of(IceCrusherBlockEntity::new,
                ICE_CRUSHER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>,
        BlockEntityType<BoilerBlockEntity>> BOILER_BE =
        BLOCK_ENTITIES.register("boiler", () ->
            BlockEntityType.Builder.of(BoilerBlockEntity::new,
                BOILER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>,
        BlockEntityType<SteamPipeBlockEntity>> STEAM_PIPE_BE =
        BLOCK_ENTITIES.register("steam_pipe", () ->
            BlockEntityType.Builder.of(SteamPipeBlockEntity::new,
                STEAM_PIPE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>,
        BlockEntityType<WaterPumpBlockEntity>> WATER_PUMP_BE =
        BLOCK_ENTITIES.register("water_pump", () ->
            BlockEntityType.Builder.of(WaterPumpBlockEntity::new,
                WATER_PUMP.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>,
        BlockEntityType<LavaHeatGeneratorBlockEntity>>
        LAVA_HEAT_GENERATOR_BE = BLOCK_ENTITIES.register(
            "lava_heat_generator", () -> BlockEntityType.Builder.of(
                LavaHeatGeneratorBlockEntity::new,
                LAVA_HEAT_GENERATOR.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>,
        BlockEntityType<SteamTurbineBlockEntity>> STEAM_TURBINE_BE =
        BLOCK_ENTITIES.register("steam_turbine", () ->
            BlockEntityType.Builder.of(SteamTurbineBlockEntity::new,
                STEAM_TURBINE.get()).build(null));
    public static final DeferredHolder<MenuType<?>,
        MenuType<SimpleMachineMenu>> SIMPLE_MACHINE_MENU =
        MENUS.register("simple_machine", () ->
            IMenuTypeExtension.create((id, inv, buf) ->
                new SimpleMachineMenu(id, inv, buf.readBlockPos())));
    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        MENUS.register(bus);
    }
    /**
     * Capabilities, all sides in this draft (facing-based IO is a
     * later decision). Direction rules match the accelerator
     * audit: consumers receive-only, generator extract-only,
     * input tanks fill-only, output tanks drain-only, item input
     * insert-valid / output extract-only. Every transfer marks
     * the block entity dirty through the handler views.
     */
    public static void registerCapabilities(RegisterCapabilitiesEvent e) {
        registerFor(e, CHILLER_BE.get());
        registerFor(e, COOLING_TANK_BE.get());
        registerFor(e, ICE_CRUSHER_BE.get());
        registerFor(e, BOILER_BE.get());
        registerFor(e, STEAM_PIPE_BE.get());
        registerFor(e, WATER_PUMP_BE.get());
        registerFor(e, LAVA_HEAT_GENERATOR_BE.get());
        registerFor(e, STEAM_TURBINE_BE.get());
    }
    private static <T extends SimpleMachineBlockEntity> void registerFor(
            RegisterCapabilitiesEvent e, BlockEntityType<T> type) {
        e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, type,
            (be, side) -> {
                if (!be.kind.hasEnergy()) return null;
                return be.kind == MachineKind.LAVA_HEAT_GENERATOR || be.kind == MachineKind.STEAM_TURBINE
                    ? Phase7Handlers.extractOnly(be.energy,
                        be::markTransferChanged)
                    : PortHandlers.receiveOnly(be.energy,
                        be::markTransferChanged, () -> true);
            });
        e.registerBlockEntity(Capabilities.FluidHandler.BLOCK, type,
            (be, side) -> switch (be.kind) {
                case CHILLER -> Phase7Handlers.inOut(be.tankIn,
                    be.tankOut, be::markTransferChanged);
                case COOLING_TANK, BOILER, STEAM_TURBINE -> Phase7Handlers.inOut(
                    be.tankIn, be.tankOut, be::markTransferChanged);
                case STEAM_PIPE -> Phase7Handlers.bothWays(be.tankIn,
                    be::markTransferChanged);
                case WATER_PUMP -> PortHandlers.drainOnly(be.tankIn,
                    be::markTransferChanged, () -> true);
                case LAVA_HEAT_GENERATOR -> lavaFluids(be);
                case ICE_CRUSHER -> null;
            });
        e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, type,
            (be, side) -> be.kind.hasInputSlot
                ? Phase7Handlers.machineItems(be.inventory,
                    stack -> Phase7Logic.validInput(be.kind, stack),
                    be.kind.hasOutputSlot, be::markTransferChanged)
                : null);
    }
    /**
     * Lava heat generator has three tanks: fill lava (tank 0) or
     * water (tank 1, routed by fluid), drain scalding (tank 2).
     * Fill routing by validator keeps one capability for pipes.
     */
    private static net.neoforged.neoforge.fluids.capability.IFluidHandler
            lavaFluids(SimpleMachineBlockEntity be) {
        var in = Phase7Handlers.inOut(be.tankIn, be.tankOut,
            be::markTransferChanged);
        return new net.neoforged.neoforge.fluids.capability.IFluidHandler() {
            public int getTanks() { return 3; }
            public net.neoforged.neoforge.fluids.FluidStack
                    getFluidInTank(int t) {
                return switch (t) {
                    case 0 -> be.tankIn.getFluid();
                    case 1 -> be.tankAux.getFluid();
                    default -> be.tankOut.getFluid();
                };
            }
            public int getTankCapacity(int t) {
                return switch (t) {
                    case 0 -> be.tankIn.getCapacity();
                    case 1 -> be.tankAux.getCapacity();
                    default -> be.tankOut.getCapacity();
                };
            }
            public boolean isFluidValid(int t,
                    net.neoforged.neoforge.fluids.FluidStack s) {
                return switch (t) {
                    case 0 -> be.tankIn.isFluidValid(s);
                    case 1 -> be.tankAux.isFluidValid(s);
                    default -> false;
                };
            }
            public int fill(net.neoforged.neoforge.fluids.FluidStack s,
                    FluidAction a) {
                if (be.tankIn.isFluidValid(s)) return in.fill(s, a);
                int filled = be.tankAux.fill(s, a);
                if (a.execute() && filled > 0) be.markTransferChanged();
                return filled;
            }
            public net.neoforged.neoforge.fluids.FluidStack drain(
                    net.neoforged.neoforge.fluids.FluidStack s,
                    FluidAction a) {
                return in.drain(s, a);
            }
            public net.neoforged.neoforge.fluids.FluidStack drain(
                    int max, FluidAction a) {
                return in.drain(max, a);
            }
        };
    }
    private Phase7Registries() {}
}
