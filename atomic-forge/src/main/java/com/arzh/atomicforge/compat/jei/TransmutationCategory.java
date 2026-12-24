package com.arzh.atomicforge.compat.jei;
import com.arzh.atomicforge.AtomicForge;
import com.arzh.atomicforge.recipe.AcceleratorRecipe;
import com.arzh.atomicforge.registry.ModRegistries;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
/** JEI category: Atomic Transmutation. Input, output, FE, time, ring. */
public class TransmutationCategory implements IRecipeCategory<AcceleratorRecipe> {
    public static final RecipeType<AcceleratorRecipe> TYPE =
        RecipeType.create(AtomicForge.ID, "transmutation", AcceleratorRecipe.class);
    private final IDrawable background;
    private final IDrawable icon;
    public TransmutationCategory(IGuiHelper guiHelper) {
        this.background = guiHelper.createBlankDrawable(170, 96);
        this.icon = guiHelper.createDrawableItemStack(
            new ItemStack(ModRegistries.CONTROLLER_ITEM.get()));
    }
    @Override public RecipeType<AcceleratorRecipe> getRecipeType() { return TYPE; }
    @Override public int getWidth() { return 170; }
    @Override public int getHeight() { return 96; }
    @Override public Component getTitle() {
        return Component.translatable("jei.atomicforge.transmutation");
    }
    @Override @SuppressWarnings("removal")
    public IDrawable getBackground() { return background; }
    @Override public IDrawable getIcon() { return icon; }
    private static ItemStack stack(String id, int count) {
        return new ItemStack(
            BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)), count);
    }
    @Override public void setRecipe(IRecipeLayoutBuilder builder,
            AcceleratorRecipe recipe, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT, 12, 14)
            .addItemStack(stack(recipe.inputItem(), recipe.inputCount()));
        if (recipe.fluidInAmount() > 0)
            builder.addSlot(RecipeIngredientRole.INPUT, 12, 40)
                .addItemStack(new ItemStack(Items.WATER_BUCKET));
        builder.addSlot(RecipeIngredientRole.OUTPUT, 132, 14)
            .addItemStack(stack(recipe.outputItem(), recipe.outputCount()));
    }
    @Override public void draw(AcceleratorRecipe recipe, IRecipeSlotsView slotsView,
            GuiGraphics graphics, double mouseX, double mouseY) {
        Font font = Minecraft.getInstance().font;
        graphics.fill(44, 21, 116, 25, 0xFF46586B);
        graphics.fill(116, 18, 124, 28, 0xFF22D3EE);
        int color = 0xFF404040;
        graphics.drawString(font, Component.translatable("jei.atomicforge.input"), 12, 2, color, false);
        graphics.drawString(font, Component.translatable("jei.atomicforge.output"), 132, 2, color, false);
        graphics.drawString(font, Component.translatable("jei.atomicforge.energy",
            recipe.totalEnergy(), recipe.energyPerTick()), 44, 36, color, false);
        graphics.drawString(font, Component.translatable("jei.atomicforge.time",
            recipe.durationTicks() / 20), 44, 48, color, false);
        graphics.drawString(font, Component.translatable("jei.atomicforge.ring",
            recipe.requiredSize(), recipe.requiredSize()), 44, 60, color, false);
        if (recipe.fluidInAmount() > 0)
            graphics.drawString(font, Component.translatable("jei.atomicforge.water",
                recipe.fluidInAmount()), 44, 72, color, false);
    }
    @Override public ResourceLocation getRegistryName(AcceleratorRecipe recipe) {
        return ResourceLocation.fromNamespaceAndPath(AtomicForge.ID,
            "transmutation/" + recipe.id());
    }
}
