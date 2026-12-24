package com.arzh.atomicforge.fluid;
import com.arzh.atomicforge.AtomicForge;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
/** Fixed-temperature fluids: cold 4C, ice -15C, scalding 85C, steam 100C.
 * Distinct fluid identity carries temperature through tanks/pipes/saves;
 * tanks reject mixing different fluids. */
public final class ThermalFluids {
    public static final DeferredRegister<FluidType> TYPES =
        DeferredRegister.create(NeoForgeRegistries.FLUID_TYPES, AtomicForge.ID);
    public static final DeferredRegister<Fluid> FLUIDS =
        DeferredRegister.create(Registries.FLUID, AtomicForge.ID);
    public static final DeferredRegister.Blocks BLOCKS =
        DeferredRegister.createBlocks(AtomicForge.ID);
    public static final DeferredRegister.Items ITEMS =
        DeferredRegister.createItems(AtomicForge.ID);
    private static DeferredHolder<FluidType, FluidType> type(String n, int tempC,
            int density, int viscosity, int light) {
        return TYPES.register(n, () -> new FluidType(FluidType.Properties.create()
            .descriptionId("fluid.atomicforge." + n)
            .density(density).viscosity(viscosity).temperature(tempC + 273)
            .lightLevel(light).canConvertToSource(false)
            .supportsBoating(false).canHydrate(false).canExtinguish(false)
            .canDrown(false).canSwim(false)));
    }
    public static final DeferredHolder<FluidType, FluidType> COLD_TYPE = type("cold_water", 4, 1000, 1000, 0);
    public static final DeferredHolder<FluidType, FluidType> ICE_TYPE = type("ice_water", -15, 1050, 1500, 0);
    public static final DeferredHolder<FluidType, FluidType> SCALDING_TYPE = type("scalding_water", 85, 965, 700, 3);
    public static final DeferredHolder<FluidType, FluidType> STEAM_TYPE = type("steam", 100, -100, 100, 0);
    private static BaseFlowingFluid.Properties props(
            DeferredHolder<FluidType, FluidType> t,
            java.util.function.Supplier<FlowingFluid> still,
            java.util.function.Supplier<FlowingFluid> flow,
            java.util.function.Supplier<Block> block,
            java.util.function.Supplier<Item> bucket) {
        return new BaseFlowingFluid.Properties(t, still, flow)
            .block(block).bucket(bucket).slopeFindDistance(2).levelDecreasePerBlock(2);
    }
    public static final DeferredHolder<Fluid, FlowingFluid> COLD = FLUIDS.register("cold_water",
        () -> new BaseFlowingFluid.Source(props(COLD_TYPE, () -> COLD.get(), () -> COLD_FLOW.get(), () -> COLD_BLOCK.get(), () -> COLD_BUCKET.get())));
    public static final DeferredHolder<Fluid, FlowingFluid> COLD_FLOW = FLUIDS.register("cold_water_flowing",
        () -> new BaseFlowingFluid.Flowing(props(COLD_TYPE, () -> COLD.get(), () -> COLD_FLOW.get(), () -> COLD_BLOCK.get(), () -> COLD_BUCKET.get())));
    public static final DeferredHolder<Fluid, FlowingFluid> ICE = FLUIDS.register("ice_water",
        () -> new BaseFlowingFluid.Source(props(ICE_TYPE, () -> ICE.get(), () -> ICE_FLOW.get(), () -> ICE_BLOCK.get(), () -> ICE_BUCKET.get())));
    public static final DeferredHolder<Fluid, FlowingFluid> ICE_FLOW = FLUIDS.register("ice_water_flowing",
        () -> new BaseFlowingFluid.Flowing(props(ICE_TYPE, () -> ICE.get(), () -> ICE_FLOW.get(), () -> ICE_BLOCK.get(), () -> ICE_BUCKET.get())));
    public static final DeferredHolder<Fluid, FlowingFluid> SCALDING = FLUIDS.register("scalding_water",
        () -> new BaseFlowingFluid.Source(props(SCALDING_TYPE, () -> SCALDING.get(), () -> SCALDING_FLOW.get(), () -> SCALDING_BLOCK.get(), () -> SCALDING_BUCKET.get())));
    public static final DeferredHolder<Fluid, FlowingFluid> SCALDING_FLOW = FLUIDS.register("scalding_water_flowing",
        () -> new BaseFlowingFluid.Flowing(props(SCALDING_TYPE, () -> SCALDING.get(), () -> SCALDING_FLOW.get(), () -> SCALDING_BLOCK.get(), () -> SCALDING_BUCKET.get())));
    public static final DeferredHolder<Fluid, FlowingFluid> STEAM = FLUIDS.register("steam",
        () -> new BaseFlowingFluid.Source(props(STEAM_TYPE, () -> STEAM.get(), () -> STEAM_FLOW.get(), () -> STEAM_BLOCK.get(), () -> STEAM_BUCKET.get())));
    public static final DeferredHolder<Fluid, FlowingFluid> STEAM_FLOW = FLUIDS.register("steam_flowing",
        () -> new BaseFlowingFluid.Flowing(props(STEAM_TYPE, () -> STEAM.get(), () -> STEAM_FLOW.get(), () -> STEAM_BLOCK.get(), () -> STEAM_BUCKET.get())));
    private static DeferredBlock<LiquidBlock> liquid(String n, DeferredHolder<Fluid, FlowingFluid> f) {
        return BLOCKS.register(n, () -> new LiquidBlock(f.get(),
            BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).mapColor(MapColor.WATER)
                .replaceable().noCollission().strength(100f).pushReaction(PushReaction.DESTROY)
                .noLootTable().liquid()));
    }
    public static final DeferredBlock<LiquidBlock> COLD_BLOCK = liquid("cold_water", COLD);
    public static final DeferredBlock<LiquidBlock> ICE_BLOCK = liquid("ice_water", ICE);
    public static final DeferredBlock<LiquidBlock> SCALDING_BLOCK = liquid("scalding_water", SCALDING);
    public static final DeferredBlock<LiquidBlock> STEAM_BLOCK = liquid("steam", STEAM);
    private static DeferredItem<BucketItem> bucket(String n, DeferredHolder<Fluid, FlowingFluid> f) {
        return ITEMS.register(n, () -> new BucketItem(f.get(),
            new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));
    }
    public static final DeferredItem<BucketItem> COLD_BUCKET = bucket("cold_water_bucket", COLD);
    public static final DeferredItem<BucketItem> ICE_BUCKET = bucket("ice_water_bucket", ICE);
    public static final DeferredItem<BucketItem> SCALDING_BUCKET = bucket("scalding_water_bucket", SCALDING);
    public static final DeferredItem<BucketItem> STEAM_BUCKET = bucket("steam_bucket", STEAM);
    public static final DeferredItem<Item> CRUSHED_ICE = ITEMS.registerSimpleItem("crushed_ice");
    public static void register(IEventBus bus) {
        TYPES.register(bus); FLUIDS.register(bus); BLOCKS.register(bus); ITEMS.register(bus);
    }
    private ThermalFluids() {}
}
