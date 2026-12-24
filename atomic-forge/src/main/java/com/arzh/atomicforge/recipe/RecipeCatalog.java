package com.arzh.atomicforge.recipe;
import com.arzh.atomicforge.AtomicForgeConfig;
import com.arzh.atomicforge.registry.ModRegistries;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
/**
 * Server-authoritative view of datapack transmutation recipes.
 * The server recipe manager is the source of truth; clients use the
 * synced copy only for GUI/JEI display. Selection is always validated
 * again on the server before it is stored or processed.
 */
public final class RecipeCatalog {
    public static final ResourceLocation NETHERITE_RECIPE =
        ResourceLocation.fromNamespaceAndPath("atomicforge", "gold_to_netherite_scrap");
    public static final ResourceLocation NONE =
        ResourceLocation.fromNamespaceAndPath("atomicforge", "none");
    /** Fallback inputs before datapack recipes sync to a client. */
    private static final Set<String> FALLBACK_INPUTS = Set.of(
        "minecraft:coal", "minecraft:copper_ingot", "minecraft:quartz",
        "minecraft:iron_ingot", "minecraft:lapis_lazuli", "minecraft:gold_ingot",
        "minecraft:redstone", "minecraft:amethyst_shard", "minecraft:prismarine_crystals");
    private RecipeCatalog() {}
    /** Enabled in JSON, or the netherite recipe switched on by server config. */
    public static boolean effectiveEnabled(RecipeHolder<TransmutationRecipe> holder) {
        if (holder.id().equals(NETHERITE_RECIPE)) {
            try { return AtomicForgeConfig.ENABLE_NETHERITE_RECIPE.get(); }
            catch (IllegalStateException e) { return false; }
        }
        return holder.value().enabled();
    }
    public static List<RecipeHolder<TransmutationRecipe>> all(Level level) {
        if (level == null) return List.of();
        return level.getRecipeManager()
            .getAllRecipesFor(ModRegistries.TRANSMUTATION_TYPE.get()).stream()
            .filter(RecipeCatalog::effectiveEnabled)
            .sorted(Comparator.comparing(h -> h.id().toString()))
            .toList();
    }
    public static RecipeHolder<TransmutationRecipe> byId(Level level, String id) {
        if (level == null || id == null || id.isEmpty()) return null;
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null) return null;
        for (RecipeHolder<TransmutationRecipe> h : all(level))
            if (h.id().equals(rl)) return h;
        return null;
    }
    /** Recipes whose input matches this stack (any count present). */
    public static List<RecipeHolder<TransmutationRecipe>> forInput(Level level, ItemStack stack) {
        if (stack.isEmpty()) return List.of();
        return all(level).stream()
            .filter(h -> h.value().input().matches(stack)).toList();
    }
    public static boolean validInput(Level level, ItemStack stack) {
        if (stack.isEmpty()) return false;
        List<RecipeHolder<TransmutationRecipe>> recipes = all(level);
        if (recipes.isEmpty() && level != null && level.isClientSide)
            return FALLBACK_INPUTS.contains(
                BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        return recipes.stream().anyMatch(h -> h.value().input().matches(stack));
    }
}
