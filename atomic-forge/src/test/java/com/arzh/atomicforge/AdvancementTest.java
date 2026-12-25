package com.arzh.atomicforge;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
/** Advancements: datapack JSON chain + server-side grant call sites.
 *  Pure text checks; test classpath intentionally has no Minecraft/Gson
 *  (same approach as Phase5RecipeTest). */
class AdvancementTest {
    private static final Path DIR = Path.of(
        "src/main/resources/data/atomicforge/advancement");
    /** Chain order: form 7x7 -> first transmutation -> steam age ->
     *  form 11x11 -> form 16x16 -> heart of the sea. */
    private static final List<String> CHAIN = List.of(
        "form_7x7", "first_transmutation", "steam_age",
        "form_11x11", "form_16x16", "heart_of_the_sea");
    private static final Set<String> VANILLA_ICONS = Set.of(
        "minecraft:copper_block", "minecraft:diamond",
        "minecraft:blast_furnace", "minecraft:iron_block",
        "minecraft:diamond_block", "minecraft:heart_of_the_sea");

    private String advancement(String name) throws Exception {
        return Files.readString(DIR.resolve(name + ".json"));
    }
    private static String str(String json, String key) {
        Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*\"([^\"]+)\"")
            .matcher(json);
        assertTrue(m.find(), key + " in " + json);
        return m.group(1);
    }

    @Test void chainParentsAndCriteria() throws Exception {
        for (int i = 0; i < CHAIN.size(); i++) {
            String name = CHAIN.get(i);
            String j = advancement(name);
            if (i == 0) {
                assertFalse(j.contains("\"parent\""),
                    "root has no parent");
                // Valid vanilla background texture (1.21.1 path form).
                assertEquals(
                    "minecraft:textures/gui/advancements/backgrounds/stone.png",
                    str(j, "background"));
            } else {
                assertEquals("atomicforge:" + CHAIN.get(i - 1),
                    str(j, "parent"), name);
            }
            // Grant-only: impossible criterion, named exactly what the
            // server helper awards, and required.
            assertEquals("minecraft:impossible", str(j, "trigger"), name);
            assertTrue(j.contains("\"trigger\": {"), name);
            assertTrue(Pattern.compile(
                "\"requirements\"\\s*:\\s*\\[\\s*\\[\\s*\"trigger\"\\s*]")
                .matcher(j).find(), name + " requirements");
            assertTrue(VANILLA_ICONS.contains(str(j, "id")),
                name + " icon is a real vanilla item");
            assertTrue(Set.of("task", "goal", "challenge")
                .contains(str(j, "frame")), name + " frame");
            assertEquals("advancement.atomicforge." + name + ".title",
                str(j, "translate"), name);
        }
        assertEquals("challenge",
            str(advancement("heart_of_the_sea"), "frame"));
    }

    @Test void langEntriesPresent() throws Exception {
        String lang = Files.readString(Path.of(
            "src/main/resources/assets/atomicforge/lang/en_us.json"));
        for (String name : CHAIN) {
            assertTrue(lang.contains(
                "\"advancement.atomicforge." + name + ".title\":"),
                name + " title lang");
            assertTrue(lang.contains(
                "\"advancement.atomicforge." + name + ".description\":"),
                name + " description lang");
        }
    }

    @Test void serverSideGrantCallSites() throws Exception {
        String helper = Files.readString(Path.of(
            "src/main/java/com/arzh/atomicforge/advancement/"
            + "AtomicForgeAdvancements.java"));
        // Criterion name in code matches the JSON criterion name.
        assertTrue(helper.contains("CRITERION = \"trigger\""));
        assertTrue(helper.contains(
            "player.getAdvancements().award(holder, CRITERION)"));
        // Server types only: no client classes anywhere in the helper.
        assertTrue(helper.contains("ServerPlayer"));
        assertTrue(helper.contains("ServerLevel"));
        assertFalse(helper.contains("net.minecraft.client"),
            "no client grant path");
        for (String name : CHAIN)
            assertTrue(helper.contains("id(\"" + name + "\")"),
                name + " id constant");

        String controller = Files.readString(Path.of(
            "src/main/java/com/arzh/atomicforge/blockentity/"
            + "AcceleratorControllerBlockEntity.java"));
        // Formation transition + periodic formed/steam safety net.
        assertTrue(controller.contains(
            "previousFormedSize != formedSize"));
        assertTrue(controller.contains("forFormedSize(formedSize)"));
        assertTrue(controller.contains("steamTank.getFluidAmount() > 0"));
        // Recipe completion grants, heart keyed on the output item id.
        assertTrue(controller.contains("FIRST_TRANSMUTATION"));
        assertTrue(controller.contains("HEART_OF_THE_SEA_ITEM"));
        assertTrue(helper.contains(
            "\"minecraft:heart_of_the_sea\""));
        // Operator attribution persisted, never sent to clients.
        assertTrue(controller.contains("putUUID(\"operatorUuid\""));
        assertFalse(controller.substring(
            controller.indexOf("getUpdateTag"))
            .contains("operatorUuid"), "operator UUID stays server-side");

        String boiler = Files.readString(Path.of(
            "src/main/java/com/arzh/atomicforge/blockentity/"
            + "BoilerBlockEntity.java"));
        assertTrue(boiler.contains("AtomicForgeAdvancements.STEAM_AGE"));
        assertTrue(boiler.contains("instanceof ServerLevel"));
    }
}
