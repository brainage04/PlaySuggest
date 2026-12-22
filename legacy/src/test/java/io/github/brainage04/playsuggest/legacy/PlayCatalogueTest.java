package io.github.brainage04.playsuggest.legacy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PlayCatalogueTest {
    @Test
    void bundledListContainsEverySourcedCodeAndMini() throws Exception {
        PlayCatalogue catalogue = PlayCatalogue.bundled();
        assertEquals(178, catalogue.entries().size());
        assertEquals(
                178, catalogue.entries().stream().map(PlayCode::code).distinct().count());
        assertTrue(contains(catalogue, "bedwars_eight_one", "Bed Wars Solo"));
        assertTrue(contains(catalogue, "duels_bridge_duel", "The Bridge Duel"));
        assertTrue(contains(catalogue, "mini_normal", "SkyWars: Mini"));
        assertTrue(contains(catalogue, "bedwars_two_one_duels", "Bed Wars Duel"));
        for (PlayCode entry : catalogue.entries()) {
            assertFalse(entry.name().contains("UNVERIFIED"), entry.code());
            assertFalse(entry.name().contains("BedWars"), entry.code());
        }
    }

    @Test
    void loadsUtf8NamesAndIgnoresSourceComments() throws Exception {
        PlayCatalogue catalogue =
                PlayCatalogue.load(new StringReader("# source\ncustom_queue=Custom Caf\u00e9\n"));
        assertEquals("Custom Caf\u00e9", catalogue.entries().get(0).name());
    }

    @Test
    void userEntriesAddAndOverrideWithoutChangingTheBase() throws Exception {
        PlayCatalogue original = PlayCatalogue.load(new StringReader("one=Original\ntwo=Second\n"));
        Map<String, String> overrides = new LinkedHashMap<>();
        overrides.put("one", "Replacement");
        overrides.put("three", "New");
        PlayCatalogue changed = original.override(overrides);
        assertEquals(3, changed.entries().size());
        assertEquals("Replacement", changed.entries().get(0).name());
        assertTrue(contains(original, "one", "Original"));
    }

    @Test
    void rejectsInvalidCodesAndBlankNames() {
        assertThrows(
                IllegalArgumentException.class,
                () -> PlayCatalogue.load(new StringReader("bad-code=Name\n")));
        assertThrows(
                IllegalArgumentException.class,
                () -> PlayCatalogue.load(new StringReader("empty= \n")));
    }

    private static boolean contains(PlayCatalogue catalogue, String code, String name) {
        for (PlayCode entry : catalogue.entries()) {
            if (entry.code().equals(code)) {
                assertFalse(entry.name().isEmpty());
                return entry.name().equals(name);
            }
        }
        return false;
    }
}
