package io.github.brainage04.playsuggest;

import com.mojang.brigadier.suggestion.Suggestions;
import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.function.UnaryOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PlaySuggest {
    public static final String MOD_ID = "playsuggest";
    public static final String MOD_NAME = "PlaySuggest";
    static final Logger LOGGER = LoggerFactory.getLogger(MOD_NAME);
    private static Path configPath;
    private static PlaySuggestSettings settings = PlaySuggestSettings.DEFAULTS;

    private PlaySuggest() {}

    public static void initialize(final Path configDir) {
        configPath = configDir.resolve(MOD_ID + ".json");
        reload();
    }

    public static Path configPath() {
        return configPath;
    }

    public static void reload() {
        settings = PlaySuggestSettings.load(configPath, settings);
    }

    static PlaySuggestSettings settings() {
        return settings;
    }

    static void change(final UnaryOperator<PlaySuggestSettings> edit) throws IOException {
        final PlaySuggestSettings read = PlaySuggestSettings.read(configPath);
        final PlaySuggestSettings changed = edit.apply(read);
        if (changed != read) {
            changed.save(configPath);
        }
        settings = changed;
    }

    public static CompletableFuture<Suggestions> addTo(
            final CompletableFuture<Suggestions> server,
            final Minecraft client,
            final String input,
            final int cursor) {
        final ServerData current = client.getCurrentServer();
        if (current == null
                || !settings.allows(current.ip)
                || !PlayCatalogue.isPlayArgument(input, cursor)) {
            return server;
        }
        final PlayCatalogue catalogue = settings.catalogue();
        return server.thenApply(
                suggestions -> PlaySuggestions.add(suggestions, input, cursor, catalogue));
    }
}
