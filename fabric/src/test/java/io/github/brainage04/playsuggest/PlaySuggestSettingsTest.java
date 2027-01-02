package io.github.brainage04.playsuggest;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class PlaySuggestSettingsTest {
    private static final int BUNDLED_CODES = 178;

    @TempDir Path temporary;
    private Path config;

    @BeforeEach
    void setUp() {
        this.config = this.temporary.resolve("config/playsuggest.json");
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "hypixel.net",
                "mc.hypixel.net:25565",
                "MC.HYPIXEL.NET.",
                "alpha.hypixel.net"
            })
    void defaultsAllowHypixel(final String host) {
        assertTrue(
                PlaySuggestSettings.load(this.config, PlaySuggestSettings.DEFAULTS).allows(host));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(
            strings = {
                "nothypixel.net",
                "hypixel.net.evil.example",
                "evilhypixel.net",
                "localhost",
                "127.0.0.1"
            })
    void defaultsRejectOtherServers(final String host) {
        assertFalse(
                PlaySuggestSettings.load(this.config, PlaySuggestSettings.DEFAULTS).allows(host));
    }

    @Test
    void exactHostsAndIpv6DoNotAllowSubdomains() throws IOException {
        final PlaySuggestSettings settings =
                this.load("{\"servers\": [\"localhost:25565\", \"::1\"]}");
        assertTrue(settings.allows("localhost:32100"));
        assertTrue(settings.allows("[::1]:25565"));
        assertFalse(settings.allows("sub.localhost"));
        assertFalse(settings.allows("hypixel.net"));
    }

    @Test
    void serverEditsIgnoreCasePortsAndRootDotsButKeepDistinctRules() throws IOException {
        final PlaySuggestSettings settings =
                this.load(
                        "{\"servers\":[\"MC.example.net.\",\"mc.example.net:25565\",\"*.example.net\",\"::1\"]}");
        assertSame(settings, settings.withServer("mc.EXAMPLE.net:25566", true));
        assertSame(settings, settings.withServer("[::1]:25565", true));
        final PlaySuggestSettings removed = settings.withServer("mc.example.net", false);
        assertEquals(List.of("*.example.net", "::1"), removed.servers());
        final PlaySuggestSettings changed =
                removed.withServer("mc.example.net", true)
                        .withServer("*.EXAMPLE.NET.", false)
                        .withServer("[::1]:25565", false);
        changed.save(this.config);
        final PlaySuggestSettings restored = PlaySuggestSettings.read(this.config);
        assertEquals(List.of("mc.example.net"), restored.servers());
        assertTrue(restored.allows("MC.example.net.:25565"));
        assertFalse(restored.allows("other.example.net"));
        assertFalse(restored.allows("::1"));
    }

    @Test
    void saveDoesNotOverwriteAnotherWritersStagingFile() throws IOException {
        final PlaySuggestSettings settings = this.load("{\"servers\":[]}");
        final Path other = this.config.resolveSibling("playsuggest.json.tmp");
        Files.writeString(other, "unfinished");
        settings.withQueue("custom", "Custom").save(this.config);
        assertEquals("unfinished", Files.readString(other));
        assertEquals("Custom", PlaySuggestSettings.read(this.config).queues().get("custom"));
    }

    @Test
    void failedReplacementCleansUpOnlyItsOwnTemporaryFile() throws IOException {
        Files.createDirectories(this.config);
        Files.writeString(this.config.resolve("keep"), "original");
        assertThrows(IOException.class, () -> PlaySuggestSettings.DEFAULTS.save(this.config));
        assertEquals("original", Files.readString(this.config.resolve("keep")));
        try (var entries = Files.list(this.config.getParent())) {
            assertEquals(List.of(this.config), entries.toList());
        }
    }

    @Test
    void firstLoadWritesTheDefaultConfig() throws IOException {
        PlaySuggestSettings.load(this.config, PlaySuggestSettings.DEFAULTS);
        assertEquals(
                """
                {
                  "servers": [
                    "hypixel.net",
                    "*.hypixel.net"
                  ],
                  "queues": {}
                }
                """,
                Files.readString(this.config));
    }

    @Test
    void userEntriesAddAndOverrideQueues() throws IOException {
        final PlayCatalogue catalogue =
                this.load(
                                "{\"queues\": {\"custom_queue\": \"Café Queue\", \"mini_normal\": \"Mini Override\"}}")
                        .catalogue();
        assertEquals(BUNDLED_CODES + 1, catalogue.entries().size());
        assertEquals("Café Queue", catalogue.entries().get("custom_queue").name());
        assertEquals("Mini Override", catalogue.entries().get("mini_normal").name());
    }

    @Test
    void badQueuesAreSkippedWithoutDroppingTheRestOfTheConfig() throws IOException {
        final PlaySuggestSettings settings =
                this.load(
                        "{\"servers\": [\"myserver.net\"], \"queues\": {\"BedWars\": \"Bed Wars\", \"foo\": \"\","
                                + " \"custom_queue\": \"Custom\"}}");
        assertTrue(settings.allows("myserver.net"));
        assertFalse(settings.allows("hypixel.net"));
        assertEquals(BUNDLED_CODES + 1, settings.catalogue().entries().size());
        assertEquals("Custom", settings.catalogue().entries().get("custom_queue").name());
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "{\"servers\": []}",
                "{\"servers\": [], \"queues\": {\"BedWars\": \"Bed Wars\"}}"
            })
    void emptyServerListDisablesSuggestions(final String text) throws IOException {
        assertFalse(this.load(text).allows("hypixel.net"));
    }

    @Test
    void aFileThatIsNotUtf8KeepsTheCurrentSettings() throws IOException {
        final PlaySuggestSettings current = this.load("{\"servers\": [\"localhost\"]}");
        final byte[] latin =
                "{\"queues\": {\"one\": \"Caf\u00e9\"}}".getBytes(StandardCharsets.ISO_8859_1);
        Files.write(this.config, latin);
        assertSame(current, PlaySuggestSettings.load(this.config, current));
        assertArrayEquals(latin, Files.readAllBytes(this.config));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "",
                "{",
                "[]",
                "{\"servers\": \"localhost\"}",
                "{\"servers\": [null]}",
                "{\"servers\": [false]}",
                "{\"servers\": [example]}",
                "{\"servers\": []} []",
                "{\"queues\": [[null, \"Queue\"]]}",
                "{\"queues\": {\"one\": \"\\u00zz\"}}",
                "{\"queues\": null}",
                "{\"queues\": {\"one\": null}}",
                "{\"servers\": [], \"server\": []}"
            })
    void anUnreadableFileKeepsTheCurrentSettingsAndStaysUntouched(final String text)
            throws IOException {
        final PlaySuggestSettings current = this.load("{\"servers\": [\"localhost\"]}");
        Files.writeString(this.config, text);
        assertSame(current, PlaySuggestSettings.load(this.config, current));
        assertEquals(text, Files.readString(this.config));
    }

    private PlaySuggestSettings load(final String text) throws IOException {
        Files.createDirectories(this.config.getParent());
        Files.writeString(this.config, text);
        return PlaySuggestSettings.load(this.config, PlaySuggestSettings.DEFAULTS);
    }
}
