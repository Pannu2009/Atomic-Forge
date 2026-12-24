package com.arzh.atomicforge.machine;
import com.arzh.atomicforge.AtomicForge;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;
/**
 * Phase 7 fluids/items are registered by another chunk
 * (atomicforge:cold_water, ice_water, scalding_water, steam,
 * crushed_ice — ids confirmed against the assets chunk).
 * Machines look them up by id and pause with a clear status instead
 * of crashing if a fluid is not registered yet, so this chunk can
 * land before or after the fluid registry chunk.
 * TODO(integration): once fluids live in ModRegistries, replace the
 * lookups with direct DeferredHolder references and delete the
 * null paths.
 */
public final class Phase7Fluids {
    private Phase7Fluids() {}
    @Nullable public static Fluid byId(String path) {
        return BuiltInRegistries.FLUID.getOptional(
            ResourceLocation.fromNamespaceAndPath(AtomicForge.ID, path))
            .orElse(null);
    }
    @Nullable public static Fluid coldWater() { return byId("cold_water"); }
    @Nullable public static Fluid iceWater() { return byId("ice_water"); }
    @Nullable public static Fluid scaldingWater() {
        return byId("scalding_water");
    }
    @Nullable public static Fluid steam() { return byId("steam"); }
    @Nullable public static Item crushedIce() {
        return BuiltInRegistries.ITEM.getOptional(
            ResourceLocation.fromNamespaceAndPath(AtomicForge.ID,
                "crushed_ice")).orElse(null);
    }
    public static boolean is(FluidStack stack, @Nullable Fluid fluid) {
        return fluid != null && !stack.isEmpty() && stack.getFluid() == fluid;
    }
    public static boolean isWater(FluidStack s) {
        return is(s, Fluids.WATER);
    }
    public static boolean isLava(FluidStack s) { return is(s, Fluids.LAVA); }
    /** Tank validator: only this fluid (rejects everything while the
     *  fluid is unregistered, so pipes never fill a dead tank). */
    public static java.util.function.Predicate<FluidStack> only(
            java.util.function.Supplier<Fluid> fluid) {
        return s -> is(s, fluid.get());
    }
}
