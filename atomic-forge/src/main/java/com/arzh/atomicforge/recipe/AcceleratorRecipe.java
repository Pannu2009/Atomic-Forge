package com.arzh.atomicforge.recipe;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
/** Experimental transmutation recipe (fictional game mechanics).
 *  Item/fluid ids are registry ids so the definition stays unit-testable. */
public record AcceleratorRecipe(String id, String inputItem, int inputCount,
        String outputItem, int outputCount, int energyPerTick, int durationTicks,
        int requiredSize, String fluidIn, int fluidInAmount,
        String fluidOut, int fluidOutAmount) {
    public static final List<AcceleratorRecipe> ALL = List.of(
        new AcceleratorRecipe("coal_to_diamond", "minecraft:coal", 8,
            "minecraft:diamond", 1, 500, 200, 7, "", 0, "", 0),
        new AcceleratorRecipe("copper_to_iron", "minecraft:copper_ingot", 4,
            "minecraft:iron_ingot", 2, 250, 100, 7, "", 0, "", 0),
        new AcceleratorRecipe("iron_to_gold", "minecraft:iron_ingot", 8,
            "minecraft:gold_ingot", 1, 1000, 400, 7, "minecraft:water", 1000, "", 0),
        new AcceleratorRecipe("sugar_to_redstone", "minecraft:sugar", 8,
            "minecraft:redstone", 4, 300, 200, 7,
            "minecraft:water", 1000, "minecraft:water", 500));
    public static AcceleratorRecipe byId(String id) {
        for (AcceleratorRecipe r : ALL) if (r.id.equals(id)) return r;
        return null;
    }
    public static Set<String> validInputItems() {
        return ALL.stream().map(AcceleratorRecipe::inputItem).collect(Collectors.toSet());
    }
    public int totalEnergy() { return energyPerTick * durationTicks; }
    /** Pure output-fit check: two output slots, each empty or same item. */
    public static boolean outputFits(String[] slotItems, int[] slotCounts,
            int slotLimit, String outItem, int outCount) {
        int remaining = outCount;
        for (int i = 0; i < slotItems.length; i++) {
            if (slotItems[i] == null || slotItems[i].isEmpty())
                remaining -= Math.min(remaining, slotLimit);
            else if (slotItems[i].equals(outItem))
                remaining -= Math.min(remaining, slotLimit - slotCounts[i]);
            if (remaining <= 0) return true;
        }
        return remaining <= 0;
    }
}
