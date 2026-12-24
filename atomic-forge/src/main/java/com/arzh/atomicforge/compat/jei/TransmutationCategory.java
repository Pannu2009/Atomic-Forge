package com.arzh.atomicforge.compat.jei;
import com.arzh.atomicforge.AtomicForge;
import com.arzh.atomicforge.recipe.TransmutationRecipe;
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
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
/** JEI category: Atomic Transmutation (datapack recipes). */
public class TransmutationCategory
        implements IRecipeCategory<RecipeHolder<TransmutationRecipe>> {
    public static final RecipeType<RecipeHolder<TransmutationRecipe>> TYPE =
        RecipeType.create(AtomicForge.ID, "transmutation",
            (Class<RecipeHolder<TransmutationRecipe>>) (Class<?>) RecipeHolder.class);
    private final IDrawable background;
    private final IDrawable icon;
    public TransmutationCategory(IGuiHelper guiHelper) {
        this.background = guiHelper.createBlankDrawable(170, 96);
        this.icon = guiHelper.createDrawableItemStack(
            new ItemStack(ModRegistries.CONTROLLER_ITEM.get()));
    }
    @Override public RecipeType<RecipeHolder<TransmutationRecipe>> getRecipeType() { return TYPE; }
    @Override public int getWidth() { return 170; }
    @Override public int getHeight() { return 96; }
    @Override public Component getTitle() {
        return Component.translatable("jei.atomicforge.transmutation");
    }
    @Override @SuppressWarnings("removal")
    public IDrawable getBackground() { return background; }
    @Override public IDrawable getIcon() { return icon; }
    @Override public void setRecipe(IRecipeLayoutBuilder builder,
            RecipeHolder<TransmutationRecipe> holder, IFocusGroup focuses) {
        TransmutationRecipe recipe = holder.value();
        builder.addSlot(RecipeIngredientRole.INPUT, 12, 14)
            .addItemStacks(recipe.input().displayStacks());
        recipe.fluidInput().ifPresent(f -> {
            var bucket = f.fluidType().getBucket();
            builder.addSlot(RecipeIngredientRole.INPUT, 12, 40)
                .addItemStack(new ItemStack(bucket == Items.AIR ? Items.BUCKET : bucket));
        });
        builder.addSlot(RecipeIngredientRole.OUTPUT, 132, 14)
            .addItemStack(recipe.output().stack());
        recipe.waste().ifPresent(w -> builder
            .addSlot(RecipeIngredientRole.OUTPUT, 132, 40)
            .addItemStack(w.stack()));
    }
    @Override public void draw(RecipeHolder<TransmutationRecipe> holder,
            IRecipeSlotsView slotsView, GuiGraphics graphics,
            double mouseX, double mouseY) {
        TransmutationRecipe recipe = holder.value();
        Font font = Minecraft.getInstance().font;
        graphics.fill(44, 21, 116, 25, 0xFF46586B);
        graphics.fill(116, 18, 124, 28, 0xFF22D3EE);
        int color = 0xFF404040;
        graphics.drawString(font, Component.translatable("jei.atomicforge.input"), 12, 2, color, false);
        graphics.drawString(font, Component.translatable("jei.atomicforge.output"), 132, 2, color, false);
        graphics.drawString(font, Component.translatable(
            "jei.atomicforge.category." + recipe.category().name().toLowerCase()),
            44, 30, color, false);
        graphics.drawString(font, Component.translatable("jei.atomicforge.energy",
            recipe.totalEnergy(), recipe.energyPerTick()), 44, 42, color, false);
        graphics.drawString(font, Component.translatable("jei.atomicforge.time",
            recipe.durationTicks() / 20), 44, 54, color, false);
        graphics.drawString(font, Component.translatable("jei.atomicforge.ring",
            recipe.minRing(), recipe.minRing()), 44, 66, color, false);
        recipe.fluidInput().ifPresent(f -> graphics.drawString(font,
            Component.translatable("jei.atomicforge.fluid", f.amount()),
            44, 78, color, false));
    }
    @Override public ResourceLocation getRegistryName(
            RecipeHolder<TransmutationRecipe> holder) {
        return holder.id();
    }
}
