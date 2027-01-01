package io.github.brainage04.playsuggest.legacy;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.junit.jupiter.api.Test;

/**
 * Guards the 1.8.9 Mixin mapping workaround: the config must reference the generated refmap, and
 * that refmap must map every selector to its production (srg) name.
 */
class MixinRefmapTest {
    private static final Path RESOURCES = Paths.get("build/resources/main");

    @Test
    void mixinConfigReferencesTheRefmap() throws Exception {
        Path config = RESOURCES.resolve("mixins.playsuggest.json");
        assertTrue(Files.isRegularFile(config), "missing " + config.toAbsolutePath());
        String json = read(config);
        assertTrue(json.contains("\"refmap\": \"mixins.playsuggest.refmap.json\""), json);
    }

    @Test
    void refmapMapsEverySelectorToItsProductionName() throws Exception {
        Path refmap = RESOURCES.resolve("mixins.playsuggest.refmap.json");
        assertTrue(
                Files.isRegularFile(refmap),
                "missing " + refmap.toAbsolutePath() + "; compileJava must have run");
        String json = read(refmap);
        assertTrue(
                json.contains(
                        "\"onAutocompleteResponse\": \"Lnet/minecraft/client/gui/GuiChat;"
                                + "func_146406_a([Ljava/lang/String;)V\""),
                json);
        assertTrue(
                json.contains(
                        "printChatMessageWithOptionalDeletion"
                                + "(Lnet/minecraft/util/IChatComponent;I)V\": "
                                + "\"Lnet/minecraft/client/gui/GuiNewChat;"
                                + "func_146234_a(Lnet/minecraft/util/IChatComponent;I)V\""),
                json);
        assertTrue(
                json.contains(
                        "\"autocompletePlayerNames\": \"Lnet/minecraft/client/gui/GuiChat;"
                                + "func_146404_p_()V\""),
                json);
        assertTrue(
                json.contains(
                        "\"inputField\": \"field_146415_a:"
                                + "Lnet/minecraft/client/gui/GuiTextField;\""),
                json);
    }

    private static String read(Path file) throws Exception {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }
}
