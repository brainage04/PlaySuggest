package io.github.brainage04.playsuggest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlayCatalogueTest {
    @TempDir Path temporary;

    @Test
    void bundledListContainsEverySourcedCodeAndMini() throws Exception {
        final PlayCatalogue catalogue = PlayCatalogue.bundled();
        assertEquals(178, catalogue.entries().size());
        assertEquals(178, catalogue.entries().stream().map(PlayCode::code).distinct().count());
        assertTrue(
                catalogue.entries().contains(new PlayCode("bedwars_eight_one", "Bed Wars Solo")));
        assertTrue(
                catalogue.entries().contains(new PlayCode("duels_bridge_duel", "The Bridge Duel")));
        assertTrue(catalogue.entries().contains(new PlayCode("mini_normal", "SkyWars: Mini")));
        assertTrue(
                catalogue
                        .entries()
                        .contains(new PlayCode("bedwars_two_one_duels", "Bed Wars Duel")));
        assertTrue(
                catalogue.entries().stream()
                        .noneMatch(entry -> entry.name().contains("UNVERIFIED")));
        assertTrue(
                catalogue.entries().stream().noneMatch(entry -> entry.name().contains("BedWars")));
    }

    @Test
    void loadsUtf8NamesAndIgnoresSourceComments() throws Exception {
        final PlayCatalogue catalogue =
                PlayCatalogue.load(new StringReader("# source\ncustom_queue=Custom Café\n"));
        assertEquals("Custom Café", catalogue.entries().getFirst().name());
    }

    @Test
    void userEntriesAddAndOverrideWithoutChangingTheBase() throws Exception {
        final PlayCatalogue original =
                PlayCatalogue.load(new StringReader("one=Original\ntwo=Second\n"));
        final PlayCatalogue changed =
                original.override(Map.of("one", "Replacement", "three", "New"));
        assertEquals(3, changed.entries().size());
        assertEquals("Replacement", changed.entries().getFirst().name());
        assertEquals("Original", original.entries().getFirst().name());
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

    @Test
    void firstLoadWritesConfigAndReadsUserOverridesOnNextLoad() throws Exception {
        final Path path = this.temporary.resolve("config/playsuggest.properties");
        final PlayCatalogue bundled = PlayCatalogue.bundled();
        assertTrue(PlaySuggestSettings.load(path, bundled).allows("mc.hypixel.net"));
        assertTrue(Files.readString(path).contains("servers=hypixel.net,*.hypixel.net"));
        Files.writeString(
                path,
                "servers=localhost:25565\nplay.custom_queue=Café Queue\nplay.mini_normal=Mini Override\n");
        final PlaySuggestSettings changed = PlaySuggestSettings.load(path, bundled);
        assertTrue(changed.allows("localhost:32100"));
        assertFalse(changed.allows("hypixel.net"));
        assertEquals(179, changed.catalogue().entries().size());
        assertEquals(
                "Mini Override",
                PlaySuggestions.filter(changed.catalogue(), "mini_normal").getFirst().name());
        assertTrue(Files.readString(path).contains("Café Queue"));
    }

    @Test
    void explicitEmptyServerListDisablesSuggestions() throws Exception {
        final Path path = this.temporary.resolve("playsuggest.properties");
        Files.writeString(path, "servers=\n");
        assertFalse(PlaySuggestSettings.load(path, PlayCatalogue.bundled()).allows("hypixel.net"));
    }

    @Test
    void badPlayLinesAreSkippedWithoutDroppingTheRestOfTheConfig() throws Exception {
        final Path path = this.temporary.resolve("playsuggest.properties");
        Files.writeString(
                path,
                "servers=myserver.net\nplay.BedWars=Bed Wars\nplay.foo=\nplay.custom_queue=Custom\n");
        final PlaySuggestSettings settings =
                PlaySuggestSettings.load(path, PlayCatalogue.bundled());
        assertTrue(settings.allows("myserver.net"));
        assertFalse(settings.allows("hypixel.net"));
        assertEquals(179, settings.catalogue().entries().size());
        assertTrue(settings.catalogue().entries().contains(new PlayCode("custom_queue", "Custom")));

        Files.writeString(path, "servers=\nplay.BedWars=Bed Wars\n");
        assertFalse(PlaySuggestSettings.load(path, PlayCatalogue.bundled()).allows("hypixel.net"));
    }
}
