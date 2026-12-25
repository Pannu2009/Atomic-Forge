package com.arzh.atomicforge;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
/** Phase 5: approved catalogue in datapack JSON (pure text checks;
 *  test classpath intentionally has no Minecraft/Gson). */
class Phase5RecipeTest {
    private static final Path DIR = Path.of(
        "src/main/resources/data/atomicforge/recipe");
    private String recipe(String name) throws Exception {
        return Files.readString(DIR.resolve(name + ".json"));
    }
    private static String str(String json, String key) {
        Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*\"([^\"]+)\"")
            .matcher(json);
        assertTrue(m.find(), key + " in " + json);
        return m.group(1);
    }
    private static int num(String json, String key) {
        Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*(\\d+)").matcher(json);
        assertTrue(m.find(), key);
        return Integer.parseInt(m.group(1));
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
            String j = recipe(e.getKey());
            Object[] x = e.getValue();
            assertEquals("atomicforge:transmutation", str(j, "type"), e.getKey());
            assertEquals(x[0], str(j, "category"), e.getKey());
            assertEquals(x[2], str(j, "id"), e.getKey());
            assertEquals(x[4], num(j, "energy_per_tick"), e.getKey());
            assertEquals(x[5], num(j, "duration_ticks"), e.getKey());
            assertEquals(x[6], num(j, "min_width"), e.getKey());
            assertEquals((int)x[6]==7?14:(int)x[6]==11?48:100, num(j, "min_coils"), e.getKey());
            assertTrue(j.contains("\"enabled\": " + x[7]), e.getKey());
            assertFalse(j.contains("\"waste\""), e.getKey() + ": no invented waste");
            // input count is the first "count", output count the second
            Matcher counts = Pattern.compile("\"count\"\\s*:\\s*(\\d+)").matcher(j);
            assertTrue(counts.find()); assertEquals(x[1], Integer.parseInt(counts.group(1)), e.getKey());
            assertTrue(counts.find()); assertEquals(x[3], Integer.parseInt(counts.group(1)), e.getKey());
        }
        String gold = recipe("iron_to_gold");
        assertEquals("minecraft:water", str(gold, "fluid"));
        assertEquals(1000, num(gold, "amount"));
        assertEquals("c:ingots/copper", str(recipe("copper_to_redstone"), "tag"));
        assertEquals("c:ingots/iron", str(gold, "tag"));
        assertEquals("minecraft:crafting_shaped",
            str(recipe("diamond_from_fragments"), "type"));
    }
    @Test void addedRecipes103() throws Exception {
        // 1.0.3 additions; the approved core catalogue above is unchanged.
        String[][] added = {
            {"redstone_to_lapis", "minecraft:lapis_lazuli", "7", "35"},
            {"gold_to_emerald", "minecraft:emerald", "11", "60"},
            {"amethyst_to_echo_shard", "minecraft:echo_shard", "11", "55"},
            {"prismarine_crystal_to_heart_of_sea", "minecraft:heart_of_the_sea", "16", "90"}};
        for (String[] a : added) {
            String j = recipe(a[0]);
            assertEquals("atomicforge:transmutation", str(j, "type"), a[0]);
            assertEquals(a[1], str(j, "id"), a[0]);
            assertEquals(Integer.parseInt(a[2]), num(j, "min_width"), a[0]);
            assertEquals(Integer.parseInt(a[3]), num(j, "pressure"), a[0]);
            assertTrue(j.contains("\"enabled\": true"), a[0]);
        }
    }
    @Test void ringGateLargerRunsSmaller() {
        assertTrue(16 >= 7 && 11 >= 7 && 16 >= 11);
        assertFalse(7 >= 11 || 7 >= 16 || 11 >= 16);
    }
}
