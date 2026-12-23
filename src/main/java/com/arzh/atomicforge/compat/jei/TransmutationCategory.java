package com.arzh.atomicforge.compat.jei;

import com.arzh.atomicforge.AtomicForge;
import com.arzh.atomicforge.TransmutationRecipes;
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
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

// JEI category: Atomic Transmutation. Shows input, output, waste, plus
// steam, coolant, time and minimum ring size for every vanilla path.
public class TransmutationCategory implements IRecipeCategory<TransmutationRecipes.Recipe> {
    public static final RecipeType<TransmutationRecipes.Recipe> TYPE =
            RecipeType.create(AtomicForge.ID, "transmutation", TransmutationRecipes.Recipe.class);

    private final IDrawable background;
    private final IDrawable icon;

    public TransmutationCategory(IGuiHelper guiHelper) {
        this.background = guiHelper.createBlankDrawable(170, 96);
        this.icon = guiHelper.createDrawableItemStack(
                new ItemStack(AtomicForge.CONTROLLER_ITEM.get()));
    }

    @Override
    public RecipeType<TransmutationRecipes.Recipe> getRecipeType() {
        return TYPE;
    }

    @Override
    public int getWidth() { return 170; }

    @Override
    public int getHeight() { return 96; }

    @Override
    public Component getTitle() {
        return Component.translatable("jei.atomicforge.transmutation");
    }

    @Override
    @SuppressWarnings("removal")
    public IDrawable getBackground() {
        return background;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, TransmutationRecipes.Recipe recipe,
                          IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT, 12, 12)
                .addItemStack(new ItemStack(recipe.input(), recipe.inputCount()));
        builder.addSlot(RecipeIngredientRole.INPUT, 12, 38)
                .addItemStack(new ItemStack(recipe.minRing() >= 11
                        ? AtomicForge.ICE_WATER_BUCKET.get()
                        : AtomicForge.COLD_WATER_BUCKET.get()));
        builder.addSlot(RecipeIngredientRole.OUTPUT, 112, 12)
                .addItemStack(new ItemStack(recipe.output(), recipe.outputCount()));
        builder.addSlot(RecipeIngredientRole.OUTPUT, 112, 38)
                .addItemStack(new ItemStack(AtomicForge.RADIOACTIVE_WASTE.get()));
    }

    @Override
    public void draw(TransmutationRecipes.Recipe recipe, IRecipeSlotsView slotsView,
                     GuiGraphics graphics, double mouseX, double mouseY) {
        Font font = Minecraft.getInstance().font;
        // Progress arrow between inputs and outputs.
        graphics.fill(42, 20, 98, 24, 0xFF46586B);
        graphics.fill(98, 17, 106, 27, 0xFF3FD2C0);
        int color = 0xFF404040;
        graphics.drawString(font, Component.translatable("jei.atomicforge.input"), 12, 2, color, false);
        graphics.drawString(font, Component.translatable("jei.atomicforge.output"), 112, 2, color, false);
        graphics.drawString(font, Component.translatable("jei.atomicforge.steam", recipe.steam()), 42, 34, color, false);
        graphics.drawString(font, Component.translatable("jei.atomicforge.coolant", recipe.coolant()), 42, 45, color, false);
        graphics.drawString(font, Component.translatable("jei.atomicforge.time", recipe.seconds()), 12, 62, color, false);
        graphics.drawString(font, Component.translatable("jei.atomicforge.ring", recipe.minRing(), recipe.minRing()), 84, 62, color, false);
        graphics.drawString(font, Component.translatable(recipe.minRing() >= 11 ? "jei.atomicforge.ice_water" : "jei.atomicforge.cold_water"),
                42, 73, color, false);
    }

    @Override
    public ResourceLocation getRegistryName(TransmutationRecipes.Recipe recipe) {
        return ResourceLocation.fromNamespaceAndPath(AtomicForge.ID,
                "transmutation/" + recipe.input().toString().replace(':', '_')
                        + "_to_" + recipe.output().toString().replace(':', '_'));
    }
}
