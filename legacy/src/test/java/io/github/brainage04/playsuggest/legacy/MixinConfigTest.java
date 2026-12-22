package io.github.brainage04.playsuggest.legacy;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** Without a minVersion Mixin logs an ERROR for the config on every start. */
class MixinConfigTest {
    private static final Path CONFIG = Paths.get("src/main/resources/mixins.playsuggest.json");

    @Test
    void configDeclaresAMinimumMixinVersion() throws Exception {
        String json = new String(Files.readAllBytes(CONFIG), StandardCharsets.UTF_8);
        assertTrue(Pattern.compile("\"minVersion\"\\s*:\\s*\"\\d+(\\.\\d+)*\"").matcher(json).find(), json);
    }
}
