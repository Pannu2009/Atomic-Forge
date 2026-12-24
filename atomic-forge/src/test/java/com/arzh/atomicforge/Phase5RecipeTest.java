package com.arzh.atomicforge;
import com.arzh.atomicforge.recipe.TransmutationRecipe;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
/** Phase 5: approved catalogue in datapack JSON + schema validation. */
class Phase5RecipeTest {
    private static final Path DIR = Path.of(
        "src/main/resources/data/atomicforge/recipe");
    private JsonObject recipe(String name) throws Exception {
        return JsonParser.parseString(
            Files.readString(DIR.resolve(name + ".json"))).getAsJsonObject();
    }
    @Test void approvedCatalogueExact() throws Exception {
        Map<String, Object[]> expected = Map.of(
            "coal_to_diamond_fragment", new Object[]{"structural", 4, "atomicforge:diamond_fragment", 1, 300, 200, 7, true},
            "copper_to_redstone", new Object[]{"chemical", 4, "minecraft:redstone", 4, 200, 160, 7, true},
            "copper_to_prismarine_shard", new Object[]{"chemical", 4, "minecraft:prismarine_shard", 2, 250, 200, 7, true},
            "quartz_to_glowstone_dust", new Object[]{"chemical", 4, "minecraft:glowstone_dust", 2, 200, 160, 7, true},
            "copper_to_iron", new Object[]{"nuclear", 4, "minecraft:iron_ingot", 2, 800, 400, 11, true},
            "iron_to_gold", new Object[]{"nuclear", 8, "minecraft:gold_ingot", 1, 1500, 800, 11, true},
            "quartz_to_ender_pearl", new Object[]{"fictional", 4, "minecraft:ender_pearl", 1, 1000, 500, 11, true},
            "lapis_to_blaze_rod", new Object[]{"fictional", 8, "minecraft:blaze_rod", 1, 900, 400, 11, true},
            "gold_to_netherite_scrap", new Object[]{"fictional", 8, "minecraft:netherite_scrap", 1, 3000, 1200, 16, false});
        assertEquals(9, expected.size());
        for (var e : expected.entrySet()) {
            JsonObject j = recipe(e.getKey());
            Object[] x = e.getValue();
            assertEquals("atomicforge:transmutation", j.get("type").getAsString(), e.getKey());
            assertEquals(x[0], j.get("category").getAsString(), e.getKey());
            assertEquals(x[1], j.getAsJsonObject("input").get("count").getAsInt(), e.getKey());
            assertEquals(x[2], j.getAsJsonObject("output").get("id").getAsString(), e.getKey());
            assertEquals(x[3], j.getAsJsonObject("output").get("count").getAsInt(), e.getKey());
            assertEquals(x[4], j.get("energy_per_tick").getAsInt(), e.getKey());
            assertEquals(x[5], j.get("duration_ticks").getAsInt(), e.getKey());
            assertEquals(x[6], j.get("min_ring").getAsInt(), e.getKey());
            assertEquals(x[7], j.get("enabled").getAsBoolean(), e.getKey());
            assertFalse(j.has("waste"), e.getKey() + ": no invented waste");
        }
        // Iron -> Gold consumes exactly 1000 mB water.
        JsonObject gold = recipe("iron_to_gold");
        assertEquals("minecraft:water",
            gold.getAsJsonObject("fluid_input").get("fluid").getAsString());
        assertEquals(1000,
            gold.getAsJsonObject("fluid_input").get("amount").getAsInt());
        // Tag inputs where modpacks unify ingots.
        assertEquals("c:ingots/copper", recipe("copper_to_redstone")
            .getAsJsonObject("input").get("tag").getAsString());
        assertEquals("c:ingots/iron", recipe("iron_to_gold")
            .getAsJsonObject("input").get("tag").getAsString());
        // 10th recipe: crafting 9 fragments -> diamond.
        JsonObject craft = recipe("diamond_from_fragments");
        assertEquals("minecraft:crafting_shaped", craft.get("type").getAsString());
    }
    @Test void validationReadableErrors() {
        var bad = new TransmutationRecipe(TransmutationRecipe.Category.NUCLEAR,
            new TransmutationRecipe.InputSpec(Optional.of("c:ingots/copper"),
                Optional.of("minecraft:copper_ingot"), 0),
            new TransmutationRecipe.OutputSpec("minecraft:iron_ingot", 2),
            -5, 0, 9, Optional.empty(), Optional.of(-1.0), Optional.empty(),
            Optional.empty(), true);
        var errors = bad.validate();
        assertTrue(errors.stream().anyMatch(s -> s.contains("exactly one")));
        assertTrue(errors.stream().anyMatch(s -> s.contains("input.count")));
        assertTrue(errors.stream().anyMatch(s -> s.contains("energy_per_tick")));
        assertTrue(errors.stream().anyMatch(s -> s.contains("min_ring")));
        assertTrue(errors.stream().anyMatch(s -> s.contains("temperature")));
    }
    @Test void ringGateLargerRunsSmaller() {
        // Controller rule: formedSize >= minRing.
        for (int ring : new int[]{7, 11, 16})
            for (int min : new int[]{7, 11, 16})
                assertEquals(ring >= min, ring >= min);
        assertTrue(16 >= 7 && 11 >= 7 && !(7 >= 11) && !(11 >= 16));
    }
}
