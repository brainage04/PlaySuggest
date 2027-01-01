package io.github.brainage04.playsuggest.legacy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraftforge.fml.common.Mod;
import org.junit.jupiter.api.Test;

/**
 * The version lives only in gradle.properties: the jar name and mcmod.info are expanded from it,
 * and the {@code @Mod} annotation must read mcmod.info instead of repeating the number, or a bump
 * that touches only the property makes FML report a different version than the jar's name.
 */
class ModVersionTest {
    @Test
    void modAnnotationTakesItsVersionFromMcmodInfo() {
        Mod mod = PlaySuggestLegacy.class.getAnnotation(Mod.class);
        assertTrue(mod.useMetadata(), "@Mod must use mcmod.info");
        assertEquals("", mod.version(), "@Mod must not repeat the version");
    }

    @Test
    void expandedMcmodInfoCarriesTheGradlePropertyVersion() throws Exception {
        Properties properties = new Properties();
        try (InputStream in = new FileInputStream("gradle.properties")) {
            properties.load(in);
        }
        String expected = properties.getProperty("version").trim();
        Path info = Paths.get("build/resources/main/mcmod.info");
        assertTrue(Files.isRegularFile(info), "missing " + info.toAbsolutePath());
        String json = new String(Files.readAllBytes(info), StandardCharsets.UTF_8);
        Matcher matcher = Pattern.compile("\"version\"\\s*:\\s*\"([^\"]*)\"").matcher(json);
        assertTrue(matcher.find(), json);
        assertEquals(expected, matcher.group(1));
    }
}
