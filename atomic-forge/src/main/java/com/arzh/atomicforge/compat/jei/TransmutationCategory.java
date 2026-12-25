package com.arzh.atomicforge.compat.jei;
import com.arzh.atomicforge.AtomicForge;
import com.arzh.atomicforge.recipe.TransmutationRecipe;
import com.arzh.atomicforge.registry.ModRegistries;
import java.util.Locale;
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
/** JEI category: Atomic Transmutation (datapack recipes).
 *  Shows the exact steam total for one run (pressure bar x 100 mB,
 *  drained over the recipe) and the coolant for one run at the
 *  minimum ring / base rate / no coolant upgrades / full speed. */
public class TransmutationCategory
        implements IRecipeCategory<RecipeHolder<TransmutationRecipe>> {
    public static final RecipeType<RecipeHolder<TransmutationRecipe>> TYPE =
        RecipeType.create(AtomicForge.ID, "transmutation",
            (Class<RecipeHolder<TransmutationRecipe>>) (Class<?>) RecipeHolder.class);
    private static final int WIDTH = 190;
    private static final int HEIGHT = 126;
    private final IDrawable background;
    private final IDrawable icon;
    public TransmutationCategory(IGuiHelper guiHelper) {
        this.background = guiHelper.createBlankDrawable(WIDTH, HEIGHT);
        this.icon = guiHelper.createDrawableItemStack(
            new ItemStack(ModRegistries.CONTROLLER_ITEM.get()));
    }
    @Override public RecipeType<RecipeHolder<TransmutationRecipe>> getRecipeType() { return TYPE; }
    @Override public int getWidth() { return WIDTH; }
    @Override public int getHeight() { return HEIGHT; }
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
        builder.addSlot(RecipeIngredientRole.OUTPUT, 152, 14)
            .addItemStack(recipe.output().stack());
        recipe.waste().ifPresent(w -> builder
            .addSlot(RecipeIngredientRole.OUTPUT, 152, 40)
            .addItemStack(w.stack()));
    }
    /** Whole numbers without a decimal, fractions trimmed to 1 place. */
    private static String trim(double value) {
        return value == Math.rint(value)
            ? Long.toString(Math.round(value))
            : String.format(Locale.ROOT, "%.1f", value);
    }
    @Override public void draw(RecipeHolder<TransmutationRecipe> holder,
            IRecipeSlotsView slotsView, GuiGraphics graphics,
            double mouseX, double mouseY) {
        TransmutationRecipe recipe = holder.value();
        Font font = Minecraft.getInstance().font;
        graphics.fill(44, 21, 140, 25, 0xFF46586B);
        graphics.fill(140, 18, 148, 28, 0xFF22D3EE);
        int color = 0xFF404040;
        graphics.drawString(font, Component.translatable("jei.atomicforge.input"), 12, 2, color, false);
        graphics.drawString(font, Component.translatable("jei.atomicforge.output"), 152, 2, color, false);
        int y = 30;
        graphics.drawString(font, Component.translatable(
            "jei.atomicforge.category." + recipe.category().name().toLowerCase(Locale.ROOT)),
            44, y, color, false); y += 12;
        graphics.drawString(font, Component.translatable("jei.atomicforge.energy",
            recipe.totalEnergy(), recipe.energyPerTick()), 44, y, color, false); y += 12;
        graphics.drawString(font, Component.translatable("jei.atomicforge.time",
            trim(recipe.durationTicks() / 20.0)), 44, y, color, false); y += 12;
        graphics.drawString(font, Component.translatable("jei.atomicforge.ring",
            recipe.minRing(), recipe.minRing()), 44, y, color, false); y += 12;
        graphics.drawString(font, Component.translatable(
            "jei.atomicforge.pressure", trim(recipe.requiredPressure())),
            44, y, color, false); y += 12;
        // Exact totals for one full run, full width under the slots.
        graphics.drawString(font, Component.translatable(
            "jei.atomicforge.steam_total", recipe.steamTotalMb()),
            12, y, color, false); y += 12;
        graphics.drawString(font, Component.translatable(
            "jei.atomicforge.coolant_total",
            trim(recipe.coolantMilliMbAtMinRing() / 1000.0)),
            12, y, color, false); y += 12;
        int fluidY = y;
        recipe.fluidInput().ifPresent(f -> graphics.drawString(font,
            Component.translatable("jei.atomicforge.fluid_input", f.amount()),
            12, fluidY, color, false));
    }
    @Override public ResourceLocation getRegistryName(
            RecipeHolder<TransmutationRecipe> holder) {
        return holder.id();
    }
}
