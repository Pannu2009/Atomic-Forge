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
        this.background = guiHelper.createBlankDrawable(150, 86);
        this.icon = guiHelper.createDrawableItemStack(
                new ItemStack(AtomicForge.CONTROLLER_ITEM.get()));
    }

    @Override
    public RecipeType<TransmutationRecipes.Recipe> getRecipeType() {
        return TYPE;
    }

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
        graphics.drawString(font, "Steam: " + recipe.steam(), 42, 34, color, false);
        graphics.drawString(font, "Coolant: " + recipe.coolant() + "mb", 42, 45, color, false);
        graphics.drawString(font, "Time: " + recipe.seconds() + "s", 12, 62, color, false);
        graphics.drawString(font, "Ring: " + recipe.minRing() + "x" + recipe.minRing() + "+",
                72, 62, color, false);
        graphics.drawString(font, recipe.minRing() >= 11 ? "Ice water -15C" : "Cold water 4C",
                42, 73, color, false);
    }

    @Override
    public ResourceLocation getRegistryName(TransmutationRecipes.Recipe recipe) {
        return ResourceLocation.fromNamespaceAndPath(AtomicForge.ID,
                "transmutation/" + recipe.output().toString().replace(':', '_'));
    }
}
