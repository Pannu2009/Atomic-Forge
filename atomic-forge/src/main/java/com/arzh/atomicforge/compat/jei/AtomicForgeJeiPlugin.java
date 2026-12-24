package com.arzh.atomicforge.compat.jei;
import com.arzh.atomicforge.AtomicForge;
import com.arzh.atomicforge.recipe.RecipeCatalog;
import com.arzh.atomicforge.registry.ModRegistries;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
/** Optional JEI support: only loaded when JEI is installed. */
@JeiPlugin
public class AtomicForgeJeiPlugin implements IModPlugin {
    @Override public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(AtomicForge.ID, "jei_plugin");
    }
    @Override public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(
            new TransmutationCategory(registration.getJeiHelpers().getGuiHelper()),
            new MachineCategory(registration.getJeiHelpers().getGuiHelper()));
    }
    @Override public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(TransmutationCategory.TYPE,
            RecipeCatalog.all(Minecraft.getInstance().level));
        registration.addRecipes(MachineCategory.TYPE, MachineCategory.recipes());
    }
    @Override public void registerRecipeTransferHandlers(
            IRecipeTransferRegistration registration) {
        registration.addRecipeTransferHandler(
            new TransmutationTransferHandler(registration.getTransferHelper()),
            TransmutationCategory.TYPE);
    }
    @Override public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(
            new ItemStack(ModRegistries.CONTROLLER_ITEM.get()), TransmutationCategory.TYPE);
        registration.addRecipeCatalyst(
            new ItemStack(ModRegistries.COIL_ITEM.get()), TransmutationCategory.TYPE);
        registration.addRecipeCatalyst(
            new ItemStack(ModRegistries.ENERGY_PORT_ITEM.get()), TransmutationCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(ModRegistries.ITEM_INPUT_PORT_ITEM.get()), TransmutationCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(ModRegistries.FLUID_INPUT_PORT_ITEM.get()), TransmutationCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(ModRegistries.STRUCTURAL_FRAME_ITEM.get()), TransmutationCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(com.arzh.atomicforge.registry.Phase7Registries.ICE_CRUSHER_ITEM.get()), MachineCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(com.arzh.atomicforge.registry.Phase7Registries.CHILLER_ITEM.get()), MachineCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(com.arzh.atomicforge.registry.Phase7Registries.COOLING_TANK_ITEM.get()), MachineCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(com.arzh.atomicforge.registry.Phase7Registries.BOILER_ITEM.get()), MachineCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(com.arzh.atomicforge.registry.Phase7Registries.STEAM_TURBINE_ITEM.get()), MachineCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(com.arzh.atomicforge.registry.Phase7Registries.WATER_PUMP_ITEM.get()), MachineCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(com.arzh.atomicforge.registry.Phase7Registries.LAVA_HEAT_GENERATOR_ITEM.get()), MachineCategory.TYPE);
    }
}
