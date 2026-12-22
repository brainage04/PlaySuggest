package io.github.brainage04.playsuggest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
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
        this.config = this.temporary.resolve("config/playsuggest.properties");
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
        assertTrue(PlaySuggestSettings.load(this.config).allows(host));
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
        assertFalse(PlaySuggestSettings.load(this.config).allows(host));
    }

    @Test
    void exactHostsAndIpv6DoNotAllowSubdomains() throws IOException {
        final PlaySuggestSettings settings = this.load("servers=localhost:25565,::1\n");
        assertTrue(settings.allows("localhost:32100"));
        assertTrue(settings.allows("[::1]:25565"));
        assertFalse(settings.allows("sub.localhost"));
        assertFalse(settings.allows("hypixel.net"));
    }

    @Test
    void firstLoadWritesTheDefaultConfig() throws IOException {
        PlaySuggestSettings.load(this.config);
        assertTrue(Files.readString(this.config).contains("servers=hypixel.net,*.hypixel.net\n"));
    }

    @Test
    void userEntriesAddAndOverrideQueues() throws IOException {
        final PlayCatalogue catalogue =
                this.load("play.custom_queue=Café Queue\nplay.mini_normal=Mini Override\n")
                        .catalogue();
        assertEquals(BUNDLED_CODES + 1, catalogue.entries().size());
        assertEquals("Café Queue", catalogue.entries().get("custom_queue").name());
        assertEquals("Mini Override", catalogue.entries().get("mini_normal").name());
    }

    @Test
    void badPlayLinesAreSkippedWithoutDroppingTheRestOfTheConfig() throws IOException {
        final PlaySuggestSettings settings =
                this.load(
                        "servers=myserver.net\nplay.BedWars=Bed Wars\nplay.foo=\nplay.custom_queue=Custom\n");
        assertTrue(settings.allows("myserver.net"));
        assertFalse(settings.allows("hypixel.net"));
        assertEquals(BUNDLED_CODES + 1, settings.catalogue().entries().size());
        assertEquals("Custom", settings.catalogue().entries().get("custom_queue").name());
    }

    @ParameterizedTest
    @ValueSource(strings = {"servers=\n", "servers=\nplay.BedWars=Bed Wars\n"})
    void emptyServerListDisablesSuggestions(final String text) throws IOException {
        assertFalse(this.load(text).allows("hypixel.net"));
    }

    @Test
    void aByteThatIsNotUtf8KeepsTheRestOfTheConfig() throws IOException {
        Files.createDirectories(this.config.getParent());
        Files.write(
                this.config,
                "servers=\nplay.one=Caf\u00e9\n".getBytes(StandardCharsets.ISO_8859_1));
        assertFalse(PlaySuggestSettings.load(this.config).allows("hypixel.net"));
    }

    @Test
    void unreadableConfigFallsBackToTheDefaults() throws IOException {
        final PlaySuggestSettings settings = this.load("servers=localhost\nplay.one=\\u00zz\n");
        assertTrue(settings.allows("hypixel.net"));
        assertFalse(settings.allows("localhost"));
    }

    private PlaySuggestSettings load(final String text) throws IOException {
        Files.createDirectories(this.config.getParent());
        Files.writeString(this.config, text);
        return PlaySuggestSettings.load(this.config);
    }
}
