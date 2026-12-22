package io.github.brainage04.playsuggest;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class ServerAllowlistTest {
    @Test
    void acceptsHypixelHostsWithPortsCaseAndTrailingDot() throws Exception {
        final PlaySuggestSettings settings = PlaySuggestSettings.defaults(PlayCatalogue.bundled());
        for (String host :
                List.of(
                        "hypixel.net",
                        "mc.hypixel.net:25565",
                        "MC.HYPIXEL.NET.",
                        "alpha.hypixel.net")) {
            assertTrue(settings.allows(host), host);
        }
    }

    @Test
    void rejectsLookalikeHostsLocalhostAndMissingServer() throws Exception {
        final PlaySuggestSettings settings = PlaySuggestSettings.defaults(PlayCatalogue.bundled());
        for (String host :
                List.of(
                        "nothypixel.net",
                        "hypixel.net.evil.example",
                        "evilhypixel.net",
                        "localhost",
                        "127.0.0.1")) {
            assertFalse(settings.allows(host), host);
        }
        assertFalse(settings.allows(null));
    }

    @Test
    void exactHostsAndIpv6CanBeConfiguredWithoutPermittingSubdomains() throws Exception {
        final PlaySuggestSettings settings =
                new PlaySuggestSettings(List.of("localhost", "::1"), PlayCatalogue.bundled());
        assertTrue(settings.allows("localhost:25565"));
        assertTrue(settings.allows("[::1]:25565"));
        assertFalse(settings.allows("sub.localhost"));
    }
}
