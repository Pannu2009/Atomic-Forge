package com.arzh.atomicforge.compat.jei;
import com.arzh.atomicforge.AtomicForge;
import com.arzh.atomicforge.fluid.ThermalFluids;
import com.arzh.atomicforge.registry.Phase7Registries;
import java.util.List;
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
/** JEI display recipes for machine processes (crusher/chiller/etc).
 *  These are not crafting recipes; the machines run them. */
public class MachineCategory implements IRecipeCategory<MachineCategory.Display> {
    public record Display(String id, ItemStack machine, ItemStack input,
            ItemStack input2, ItemStack output, String line1, String line2) {}
    public static final RecipeType<Display> TYPE =
        RecipeType.create(AtomicForge.ID, "machine", Display.class);
    private final IDrawable background;
    private final IDrawable icon;
    public MachineCategory(IGuiHelper guiHelper) {
        this.background = guiHelper.createBlankDrawable(170, 72);
        this.icon = guiHelper.createDrawableItemStack(
            new ItemStack(Phase7Registries.ICE_CRUSHER_ITEM.get()));
    }
    public static List<Display> recipes() {
        ItemStack crushed24 = new ItemStack(ThermalFluids.CRUSHED_ICE.get(), 24);
        ItemStack crushed48 = new ItemStack(ThermalFluids.CRUSHED_ICE.get(), 48);
        ItemStack crushed64 = new ItemStack(ThermalFluids.CRUSHED_ICE.get(), 64);
        ItemStack crushed1 = new ItemStack(ThermalFluids.CRUSHED_ICE.get());
        return List.of(
            new Display("ice_crusher_ice", stack(Phase7Registries.ICE_CRUSHER_ITEM.get()),
                new ItemStack(Items.ICE), ItemStack.EMPTY, crushed24,
                "Ice Crusher", "FE + 2s"),
            new Display("ice_crusher_packed", stack(Phase7Registries.ICE_CRUSHER_ITEM.get()),
                new ItemStack(Items.PACKED_ICE), ItemStack.EMPTY, crushed48,
                "Ice Crusher", "FE + 2s"),
            new Display("ice_crusher_blue", stack(Phase7Registries.ICE_CRUSHER_ITEM.get()),
                new ItemStack(Items.BLUE_ICE), ItemStack.EMPTY, crushed64,
                "Ice Crusher", "FE + 2s"),
            new Display("chiller_cold", stack(Phase7Registries.CHILLER_ITEM.get()),
                new ItemStack(Items.WATER_BUCKET), ItemStack.EMPTY,
                new ItemStack(ThermalFluids.COLD_BUCKET.get()),
                "Chiller: 1000 mB", "100 FE/t, 4s"),
            new Display("chiller_ice", stack(Phase7Registries.CHILLER_ITEM.get()),
                new ItemStack(ThermalFluids.COLD_BUCKET.get()), ItemStack.EMPTY,
                new ItemStack(ThermalFluids.ICE_BUCKET.get()),
                "Chiller: 1000 mB", "400 FE/t, 10s"),
            new Display("cooling_tank", stack(Phase7Registries.COOLING_TANK_ITEM.get()),
                new ItemStack(Items.WATER_BUCKET), crushed1,
                new ItemStack(ThermalFluids.COLD_BUCKET.get()),
                "Cooling Tank", "250 mB per crushed ice"),
            new Display("boiler", stack(Phase7Registries.BOILER_ITEM.get()),
                new ItemStack(Items.WATER_BUCKET), ItemStack.EMPTY,
                ItemStack.EMPTY,
                "Boiler: 1000 mB -> Steam", "Fuel heat; scalding faster"),
            new Display("steam_turbine", stack(Phase7Registries.STEAM_TURBINE_ITEM.get()),
                ItemStack.EMPTY, ItemStack.EMPTY,
                new ItemStack(Items.WATER_BUCKET),
                "Steam Turbine", "Steam -> FE + water"),
            new Display("water_pump", stack(Phase7Registries.WATER_PUMP_ITEM.get()),
                ItemStack.EMPTY, ItemStack.EMPTY,
                new ItemStack(Items.WATER_BUCKET),
                "Water Pump", "50 FE/t, 100 mB/t"),
            new Display("lava_heat", stack(Phase7Registries.LAVA_HEAT_GENERATOR_ITEM.get()),
                new ItemStack(Items.LAVA_BUCKET), ItemStack.EMPTY,
                new ItemStack(ThermalFluids.SCALDING_BUCKET.get()),
                "Lava Heat Generator", "Finite FE + scalding"));
    }
    private static ItemStack stack(net.minecraft.world.item.Item item) {
        return new ItemStack(item);
    }
    @Override public RecipeType<Display> getRecipeType() { return TYPE; }
    @Override public int getWidth() { return 170; }
    @Override public int getHeight() { return 72; }
    @Override public Component getTitle() {
        return Component.translatable("jei.atomicforge.machine");
    }
    @Override @SuppressWarnings("removal")
    public IDrawable getBackground() { return background; }
    @Override public IDrawable getIcon() { return icon; }
    @Override public void setRecipe(IRecipeLayoutBuilder builder,
            Display recipe, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.CATALYST, 12, 26)
            .addItemStack(recipe.machine());
        if (!recipe.input().isEmpty())
            builder.addSlot(RecipeIngredientRole.INPUT, 44, 14)
                .addItemStack(recipe.input());
        if (!recipe.input2().isEmpty())
            builder.addSlot(RecipeIngredientRole.INPUT, 44, 36)
                .addItemStack(recipe.input2());
        builder.addSlot(RecipeIngredientRole.OUTPUT, 132, 26)
            .addItemStack(recipe.output());
    }
    @Override public void draw(Display recipe, IRecipeSlotsView slotsView,
            GuiGraphics graphics, double mouseX, double mouseY) {
        Font font = Minecraft.getInstance().font;
        graphics.fill(70, 32, 116, 36, 0xFF46586B);
        graphics.fill(116, 29, 124, 39, 0xFF22D3EE);
        graphics.drawString(font, recipe.line1(), 44, 2, 0xFF404040, false);
        graphics.drawString(font, recipe.line2(), 70, 44, 0xFF404040, false);
    }
    @Override public ResourceLocation getRegistryName(Display recipe) {
        return ResourceLocation.fromNamespaceAndPath(AtomicForge.ID, recipe.id());
    }
}
