package com.arzh.atomicforge;

import java.util.List;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

// Vanilla-only transmutation paths. Proton idea: changing an element
// costs steam, coolant and time; bigger rings run the same recipe
// faster. JEI and the Patchouli book read this same list.
public final class TransmutationRecipes {
    public record Recipe(Item input, int inputCount, Item output, int outputCount,
                         int steam, int coolant, int baseTicks, int minRing) {
        public double seconds() {
            return baseTicks / 20.0;
        }
    }

    public static final List<Recipe> ALL = List.of(
            // Carbon (6) squeezed into diamond crystal by pressure.
            new Recipe(Items.COAL, 8, Items.DIAMOND, 1, 4000, 1000, 600, 7),
            // Copper (29) down to iron (26).
            new Recipe(Items.COPPER_INGOT, 4, Items.IRON_INGOT, 2, 2000, 1000, 400, 7),
            // Sugar chemistry (C12H22O11) into redstone.
            new Recipe(Items.SUGAR, 8, Items.REDSTONE, 4, 1500, 1000, 300, 7),
            // Quartz (silicon+oxygen) into amethyst crystal.
            new Recipe(Items.QUARTZ, 4, Items.AMETHYST_SHARD, 2, 2500, 1000, 500, 7),
            // Iron (26) up to gold (79): heavy proton climb, needs 9x9+.
            new Recipe(Items.IRON_INGOT, 8, Items.GOLD_INGOT, 1, 6000, 1000, 800, 9),
            // Diamond carbon rebuilt as emerald, ice-cooled ring only.
            new Recipe(Items.DIAMOND, 1, Items.EMERALD, 1, 8000, 1000, 900, 11),
            // Gold (79) pushed to netherite scrap, endgame.
            new Recipe(Items.GOLD_INGOT, 8, Items.NETHERITE_SCRAP, 1, 12000, 1000, 1200, 11));

    private TransmutationRecipes() { }

    public static Recipe find(Item input, int count, int ringSize) {
        for (Recipe recipe : ALL) {
            if (recipe.input() == input && count >= recipe.inputCount()
                    && ringSize >= recipe.minRing()) {
                return recipe;
            }
        }
        return null;
    }

    public static boolean isInput(Item item) {
        for (Recipe recipe : ALL) {
            if (recipe.input() == item) return true;
        }
        return false;
    }
}
