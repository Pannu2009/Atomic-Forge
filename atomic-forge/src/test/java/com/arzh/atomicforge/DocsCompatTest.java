package com.arzh.atomicforge;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
/** 1.0.4 docs/compat lane: Patchouli thermal pages, JEI totals lang,
 *  Almost Unified guidance. Pure text checks (no Minecraft/Gson on
 *  the test classpath), same style as Phase5RecipeTest. */
class DocsCompatTest {
    private static final Path GUIDE = Path.of(
        "src/main/resources/assets/atomicforge/patchouli_books/guide/en_us");
    private String read(Path p) throws Exception { return Files.readString(p).replace(": ", ":"); }

    @Test void patchouliThermalPagesExist() throws Exception {
        String category = read(GUIDE.resolve("categories/thermal.json"));
        assertTrue(category.contains("\"icon\": \"atomicforge:boiler\""), category);
        String[][] entries = {
            {"boiler_steam_pressure", "100 mB of steam = 1 bar", "atomicforge:boiler"},
            {"chiller_coolant_loop", "50 mB/s", "atomicforge:chiller"},
            {"tier_comparison", "932 blocks", "atomicforge:accelerator_controller"}};
        for (String[] e : entries) {
            String j = read(GUIDE.resolve("entries/thermal/" + e[0] + ".json"));
            assertTrue(j.contains("\"category\": \"atomicforge:thermal\""), e[0]);
            assertTrue(j.contains(e[1]), e[0] + " missing: " + e[1]);
            assertTrue(j.contains("\"icon\": \"" + e[2] + "\""), e[0]);
            // Balanced braces is the cheap no-Gson JSON sanity check.
            assertEquals(j.chars().filter(c -> c == '{').count(),
                j.chars().filter(c -> c == '}').count(), e[0]);
        }
        String book = read(Path.of(
            "src/main/resources/data/atomicforge/patchouli_books/guide/book.json"));
        assertTrue(book.contains("thermal/boiler_steam_pressure"), book);
    }

    @Test void jeiTotalsLangAndCode() throws Exception {
        String lang = read(Path.of(
            "src/main/resources/assets/atomicforge/lang/en_us.json"));
        assertTrue(lang.contains("\"jei.atomicforge.steam_total\""), lang);
        assertTrue(lang.contains("\"jei.atomicforge.coolant_total\""), lang);
        String category = read(Path.of(
            "src/main/java/com/arzh/atomicforge/compat/jei/TransmutationCategory.java"));
        assertTrue(category.contains("steamTotalMb()"), category);
        assertTrue(category.contains("coolantMilliMbAtMinRing()"), category);
        String recipe = read(Path.of(
            "src/main/java/com/arzh/atomicforge/recipe/TransmutationRecipe.java"));
        // Exact steam total: pressure bar x 100 mB.
        assertTrue(recipe.contains("requiredPressure() * 100.0"), recipe);
        // Malformed recipes must not throw out of the constructor.
        assertFalse(recipe.contains("throw new IllegalArgumentException"), recipe);
    }

    @Test void almostUnifiedDocs() throws Exception {
        String readme = read(Path.of("README.md"));
        assertTrue(readme.contains("ignored_recipe_types"), readme);
        assertTrue(readme.contains("atomicforge:transmutation"), readme);
        assertTrue(readme.contains("config/almostunified/unification/"), readme);
        String known = read(Path.of("KNOWN-ISSUES.md"));
        assertFalse(known.contains("Temperature/pressure recipe fields"), known);
        assertTrue(known.contains("Pressure is enforced"), known);
        assertTrue(known.contains("NOT TESTED"), known);
    }
}
