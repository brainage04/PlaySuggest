package io.github.brainage04.playsuggest.legacy;

import static org.junit.jupiter.api.Assertions.assertSame;

import io.github.brainage04.playsuggest.PlaySuggestSettings;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The Gson of Minecraft 1.8.9 throws other exceptions than today's. */
class BrokenConfigTest {
    @TempDir Path temporary;

    @Test
    void aBrokenFileKeepsTheSettings() throws IOException {
        Path config = temporary.resolve("playsuggest.json");
        for (String broken :
                new String[] {
                    "",
                    "{",
                    "[]",
                    "null",
                    "{\"servers\": [example]}",
                    "{\"servers\": []} []",
                    "{\"queues\": [[null, \"Queue\"]]}",
                    "{\"queues\": {\"one\": \"\\u00zz\"}}"
                }) {
            Files.write(config, broken.getBytes(StandardCharsets.UTF_8));
            assertSame(
                    PlaySuggestSettings.DEFAULTS,
                    PlaySuggestSettings.load(config, PlaySuggestSettings.DEFAULTS),
                    broken);
        }
    }
}
