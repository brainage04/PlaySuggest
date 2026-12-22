package io.github.brainage04.playsuggest;

import com.mojang.brigadier.suggestion.Suggestions;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

public final class PlaySuggest {
    public static final String MOD_ID = "playsuggest";
    private static Path configPath;
    private static PlaySuggestSettings settings;

    private PlaySuggest() {}

    public static void initialize(final Path configDir) {
        configPath = configDir.resolve(MOD_ID + ".properties");
        reload();
    }

    public static Path configPath() {
        return configPath;
    }

    public static void reload() {
        settings = PlaySuggestSettings.load(configPath);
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
