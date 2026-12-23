package com.arzh.atomicforge.compat.jei;

import com.arzh.atomicforge.AtomicForge;
import com.arzh.atomicforge.TransmutationRecipes;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

// Optional JEI support: only loaded when JEI is installed.
@JeiPlugin
public class AtomicForgeJeiPlugin implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(AtomicForge.ID, "jei_plugin");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(
                new TransmutationCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(TransmutationCategory.TYPE, TransmutationRecipes.ALL);
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(
                new ItemStack(AtomicForge.CONTROLLER_ITEM.get()), TransmutationCategory.TYPE);
        registration.addRecipeCatalyst(
                new ItemStack(AtomicForge.CORE_ITEM.get()), TransmutationCategory.TYPE);
        registration.addRecipeCatalyst(
                new ItemStack(AtomicForge.COIL_ITEM.get()), TransmutationCategory.TYPE);
        registration.addRecipeCatalyst(
                new ItemStack(AtomicForge.INPUT_PORT_ITEM.get()), TransmutationCategory.TYPE);
        registration.addRecipeCatalyst(
                new ItemStack(AtomicForge.OUTPUT_PORT_ITEM.get()), TransmutationCategory.TYPE);
    }
}
