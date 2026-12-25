package com.arzh.atomicforge.recipe;
import com.arzh.atomicforge.AtomicForgeConfig;
import com.arzh.atomicforge.machine.RecipeIndex;
import com.arzh.atomicforge.registry.ModRegistries;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
/**
 * Server-authoritative view of datapack transmutation recipes.
 * The server recipe manager is the source of truth; clients use the
 * synced copy only for GUI/JEI display. Selection is always validated
 * again on the server before it is stored or processed.
 *
 * Lookups go through an immutable {@link RecipeIndex} (by id and by
 * input item, tag inputs expanded at build time) cached per recipe
 * manager, so the integrated server and the client keep separate
 * snapshots and per-tick lookups never rescan the catalogue. The
 * cache is invalidated on datapack reload, tag updates and client
 * recipe sync (wired in AtomicForge); the netherite config toggle is
 * part of the snapshot key, so flipping it rebuilds immediately.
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
    private record Snapshot(boolean netheriteEnabled,
            RecipeIndex<ResourceLocation, Item,
                RecipeHolder<TransmutationRecipe>> index) {}
    private static final Map<RecipeManager, Snapshot> CACHE =
        Collections.synchronizedMap(new WeakHashMap<>());
    private RecipeCatalog() {}
    /** Drop every cached snapshot; next lookup rebuilds from the
     *  (reloaded) recipe manager and current tags. */
    public static void invalidate() {
        synchronized (CACHE) { CACHE.clear(); }
    }
    private static boolean netheriteEnabled() {
        try { return AtomicForgeConfig.ENABLE_NETHERITE_RECIPE.get(); }
        catch (IllegalStateException e) { return false; }
    }
    /** Enabled in JSON, or the netherite recipe switched on by server config. */
    public static boolean effectiveEnabled(RecipeHolder<TransmutationRecipe> holder) {
        if (holder.id().equals(NETHERITE_RECIPE)) {
            // Config may switch the shipped (enabled=false) recipe on,
            // but must never resurrect a malformed/AU-mangled copy:
            // those load disabled and validate() still reports why.
            if (!holder.value().validate().isEmpty()) return false;
            return netheriteEnabled();
        }
        return holder.value().enabled();
    }
    private static Snapshot snapshot(Level level) {
        RecipeManager manager = level.getRecipeManager();
        boolean netherite = netheriteEnabled();
        synchronized (CACHE) {
            Snapshot cached = CACHE.get(manager);
            if (cached != null && cached.netheriteEnabled() == netherite)
                return cached;
            List<RecipeHolder<TransmutationRecipe>> enabled = manager
                .getAllRecipesFor(ModRegistries.TRANSMUTATION_TYPE.get())
                .stream()
                .filter(h -> h.id().equals(NETHERITE_RECIPE)
                    ? netherite : h.value().enabled())
                .sorted(Comparator.comparing(h -> h.id().toString()))
                .toList();
            List<RecipeIndex.Entry<ResourceLocation, Item,
                    RecipeHolder<TransmutationRecipe>>> entries =
                new ArrayList<>(enabled.size());
            for (RecipeHolder<TransmutationRecipe> h : enabled)
                entries.add(new RecipeIndex.Entry<>(h.id(),
                    inputItems(h.value().input()), h));
            Snapshot built = new Snapshot(netherite,
                RecipeIndex.build(entries));
            CACHE.put(manager, built);
            return built;
        }
    }
    /** Every item this input accepts right now: the item itself, or
     *  the tag's current members. Mirrors InputSpec.matches, which
     *  only ever looks at the item, never stack components. */
    private static List<Item> inputItems(TransmutationRecipe.InputSpec input) {
        if (input.tag().isPresent()) {
            ResourceLocation id = ResourceLocation.tryParse(input.tag().get());
            if (id == null) return List.of();
            List<Item> items = new ArrayList<>();
            BuiltInRegistries.ITEM
                .getTagOrEmpty(TagKey.create(Registries.ITEM, id))
                .forEach(h -> items.add(h.value()));
            return items;
        }
        if (input.item().isPresent()) {
            ResourceLocation id = ResourceLocation.tryParse(input.item().get());
            if (id == null) return List.of();
            Item item = BuiltInRegistries.ITEM.get(id);
            return item == Items.AIR ? List.of() : List.of(item);
        }
        return List.of();
    }
    public static List<RecipeHolder<TransmutationRecipe>> all(Level level) {
        if (level == null) return List.of();
        return snapshot(level).index().all();
    }
    public static RecipeHolder<TransmutationRecipe> byId(Level level, String id) {
        if (level == null || id == null || id.isEmpty()) return null;
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null) return null;
        return snapshot(level).index().byId(rl);
    }
    /** Recipes whose input matches this stack (any count present). */
    public static List<RecipeHolder<TransmutationRecipe>> forInput(Level level, ItemStack stack) {
        if (level == null || stack.isEmpty()) return List.of();
        return snapshot(level).index().forInput(stack.getItem());
    }
    public static boolean validInput(Level level, ItemStack stack) {
        if (level == null || stack.isEmpty()) return false;
        Snapshot snapshot = snapshot(level);
        if (snapshot.index().isEmpty() && level.isClientSide)
            return FALLBACK_INPUTS.contains(
                BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        return !snapshot.index().forInput(stack.getItem()).isEmpty();
    }
}
