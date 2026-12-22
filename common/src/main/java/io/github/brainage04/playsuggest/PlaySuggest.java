package io.github.brainage04.playsuggest;

import com.mojang.brigadier.suggestion.Suggestions;
import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PlaySuggest {
    public static final Logger LOGGER = LoggerFactory.getLogger("playsuggest");
    private static Path configPath;
    private static PlayCatalogue bundled;
    private static volatile PlaySuggestSettings settings;

    private PlaySuggest() {}

    public static void initialize(final Path configDir) {
        configPath = configDir.resolve("playsuggest.properties");
        try {
            bundled = PlayCatalogue.bundled();
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Cannot load PlaySuggest's bundled catalogue", exception);
        }
        reload();
    }

    public static Path configPath() {
        if (configPath == null) {
            throw new IllegalStateException("PlaySuggest is not initialised");
        }
        return configPath;
    }

    public static synchronized void reload() {
        final PlayCatalogue catalogue = bundled;
        if (catalogue == null) {
            return;
        }
        try {
            settings = PlaySuggestSettings.load(configPath, catalogue);
        } catch (IOException | IllegalArgumentException exception) {
            LOGGER.error(
                    "Cannot read {}; using bundled defaults until reconnect",
                    configPath,
                    exception);
            settings = PlaySuggestSettings.defaults(catalogue);
        }
    }

    public static CompletableFuture<Suggestions> addTo(
            final CompletableFuture<Suggestions> server,
            final Minecraft client,
            final String input,
            final int cursor) {
        final PlaySuggestSettings snapshot = settings;
        if (snapshot == null
                || client.getCurrentServer() == null
                || !snapshot.allows(client.getCurrentServer().ip)
                || !PlaySuggestions.isPlayArgument(input, cursor)) {
            return server;
        }
        return server.thenApply(
                suggestions ->
                        PlaySuggestions.add(suggestions, input, cursor, snapshot.catalogue()));
    }
}
