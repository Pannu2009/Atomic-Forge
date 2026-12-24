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
            "minecraft:water", 1000, "minecraft:water", 500),
        // Phase 4 low-tier experimental recipes. Listed after the bulk
        // recipes so 8 iron / 8 coal still prefer the bulk conversion.
        new AcceleratorRecipe("iron_to_gold_nugget", "minecraft:iron_ingot", 1,
            "minecraft:gold_nugget", 1, 200, 100, 7, "", 0, "", 0),
        new AcceleratorRecipe("coal_to_diamond_fragment", "minecraft:coal", 4,
            "atomicforge:diamond_fragment", 1, 300, 200, 7, "", 0, "", 0));
    public static AcceleratorRecipe byId(String id) {
        for (AcceleratorRecipe r : ALL) if (r.id.equals(id)) return r;
        return null;
    }
    public static Set<String> validInputItems() {
        return ALL.stream().map(AcceleratorRecipe::inputItem).collect(Collectors.toSet());
    }
    public int totalEnergy() { return energyPerTick * durationTicks; }
    /** Pure validation: empty list means the recipe definition is sane. */
    public java.util.List<String> validate() {
        java.util.List<String> errors = new java.util.ArrayList<>();
        if (inputItem == null || !inputItem.contains(":")) errors.add("inputItem");
        if (outputItem == null || !outputItem.contains(":")) errors.add("outputItem");
        if (inputCount <= 0 || inputCount > 64) errors.add("inputCount");
        if (outputCount <= 0 || outputCount > 128) errors.add("outputCount");
        if (energyPerTick <= 0) errors.add("energyPerTick");
        if (durationTicks <= 0) errors.add("durationTicks");
        if (requiredSize != 7 && requiredSize != 11 && requiredSize != 16)
            errors.add("requiredSize");
        if (fluidInAmount < 0 || fluidOutAmount < 0) errors.add("fluidAmount");
        return errors;
    }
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
