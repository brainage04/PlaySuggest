package io.github.brainage04.playsuggest.legacy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlaySuggestSettingsTest {
    @TempDir File temporary;

    @Test
    void acceptsHypixelHostsWithPortsCaseAndTrailingDot() {
        PlaySuggestSettings settings = defaults();
        for (String host : Arrays.asList(
                "hypixel.net", "mc.hypixel.net:25565", "MC.HYPIXEL.NET.", "alpha.hypixel.net")) {
            assertTrue(settings.allows(host), host);
        }
    }

    @Test
    void rejectsLookalikeHostsLocalhostAndMissingServer() {
        PlaySuggestSettings settings = defaults();
        for (String host : Arrays.asList(
                "nothypixel.net", "hypixel.net.evil.example", "evilhypixel.net", "localhost",
                "127.0.0.1")) {
            assertFalse(settings.allows(host), host);
        }
        assertFalse(settings.allows(null));
    }

    @Test
    void exactHostsAndIpv6CanBeConfiguredWithoutPermittingSubdomains() {
        PlaySuggestSettings settings =
                new PlaySuggestSettings(Arrays.asList("localhost", "::1"), bundled());
        assertTrue(settings.allows("localhost:25565"));
        assertTrue(settings.allows("[::1]:25565"));
        assertFalse(settings.allows("sub.localhost"));
    }

    @Test
    void firstLoadWritesConfigAndReadsUserOverridesOnNextLoad() throws Exception {
        File path = new File(temporary, "config/playsuggest.properties");
        PlaySuggestSettings first = PlaySuggestSettings.load(path, bundled());
        assertTrue(first.allows("mc.hypixel.net"));
        assertTrue(read(path).contains("servers=hypixel.net,*.hypixel.net"));

        write(path, "servers=localhost:25565\n"
                + "play.custom_queue=Caf\u00e9 Queue\n"
                + "play.mini_normal=Mini Override\n");
        PlaySuggestSettings changed = PlaySuggestSettings.load(path, bundled());
        assertTrue(changed.allows("localhost:32100"));
        assertFalse(changed.allows("hypixel.net"));
        assertEquals(179, changed.catalogue().entries().size());
        assertEquals(
                "Mini Override", PlayCompletion.filter(changed.catalogue(), "mini_normal").get(0).name());
    }

    @Test
    void explicitEmptyServerListDisablesSuggestions() throws Exception {
        File path = new File(temporary, "playsuggest.properties");
        write(path, "servers=\n");
        assertFalse(PlaySuggestSettings.load(path, bundled()).allows("hypixel.net"));
    }

    @Test
    void badPlayLinesAreSkippedWithoutDroppingTheRestOfTheConfig() throws Exception {
        File path = new File(temporary, "playsuggest.properties");
        write(path, "servers=myserver.net\n"
                + "play.BedWars=Bed Wars\n"
                + "play.foo=\n"
                + "play.custom_queue=Custom\n");
        PlaySuggestSettings settings = PlaySuggestSettings.load(path, bundled());
        assertTrue(settings.allows("myserver.net"));
        assertFalse(settings.allows("hypixel.net"));
        assertEquals(179, settings.catalogue().entries().size());
        assertEquals("Custom", PlayCompletion.filter(settings.catalogue(), "custom_queue").get(0).name());

        write(path, "servers=\nplay.BedWars=Bed Wars\n");
        assertFalse(PlaySuggestSettings.load(path, bundled()).allows("hypixel.net"));
    }

    private static PlaySuggestSettings defaults() {
        return PlaySuggestSettings.defaults(bundled());
    }

    private static PlayCatalogue bundled() {
        try {
            return PlayCatalogue.bundled();
        } catch (IOException exception) {
            throw new AssertionError(exception);
        }
    }

    private static String read(File file) throws IOException {
        return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
    }

    private static void write(File file, String text) throws IOException {
        file.getParentFile().mkdirs();
        Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
    }
}
