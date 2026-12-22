package io.github.brainage04.playsuggest;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public record PlaySuggestSettings(List<String> servers, PlayCatalogue catalogue) {
    private static final Logger LOGGER = LoggerFactory.getLogger("playsuggest");
    private static final String CODE_KEY_PREFIX = "play.";
    private static final String DEFAULT_SERVERS = "hypixel.net,*.hypixel.net";
    private static final String DEFAULT_CONFIG =
            """
            # Allowed server hosts, comma-separated. *.example.net matches subdomains only.
            # Ports are ignored. An empty list disables the mod. Changes apply on reconnect.
            servers=%s
            # Add a queue or override a bundled name with play.CODE=Human name, for example:
            # play.bedwars_eight_one=Bed Wars Solo
            """
                    .formatted(DEFAULT_SERVERS);

    public PlaySuggestSettings {
        servers = List.copyOf(servers);
    }

    public static PlaySuggestSettings defaults(final PlayCatalogue catalogue) {
        return new PlaySuggestSettings(List.of(DEFAULT_SERVERS.split(",")), catalogue);
    }

    public static PlaySuggestSettings load(final Path path, final PlayCatalogue bundled)
            throws IOException {
        if (!Files.exists(path)) {
            Files.createDirectories(path.getParent());
            Files.writeString(path, DEFAULT_CONFIG, StandardCharsets.UTF_8);
        }
        final Properties config = new Properties();
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            config.load(reader);
        }
        final List<String> servers = new ArrayList<>();
        for (String server : config.getProperty("servers", DEFAULT_SERVERS).split(",")) {
            if (!server.isBlank()) {
                servers.add(host(server));
            }
        }
        final Map<String, String> overrides = new LinkedHashMap<>();
        for (String key : config.stringPropertyNames()) {
            if (!key.startsWith(CODE_KEY_PREFIX)) {
                continue;
            }
            final String code = key.substring(CODE_KEY_PREFIX.length());
            final String name = config.getProperty(key);
            if (PlayCatalogue.isValidEntry(code, name)) {
                overrides.put(code, name);
            } else {
                LOGGER.warn(
                        "Skipping {} in {}: codes use a-z, 0-9 and _ and names cannot be blank",
                        key,
                        path);
            }
        }
        return new PlaySuggestSettings(servers, bundled.override(overrides));
    }

    public boolean allows(final String address) {
        if (address == null) {
            return false;
        }
        final String candidate = host(address);
        for (String allowed : this.servers) {
            if (allowed.startsWith("*.")) {
                final String suffix = allowed.substring(1);
                if (candidate.endsWith(suffix) && candidate.length() > suffix.length()) {
                    return true;
                }
            } else if (candidate.equals(allowed)) {
                return true;
            }
        }
        return false;
    }

    private static String host(final String address) {
        String host = address.strip().toLowerCase(Locale.ROOT);
        if (host.startsWith("[")) {
            final int close = host.indexOf(']');
            if (close >= 0) {
                host = host.substring(1, close);
            }
        } else {
            final int colon = host.indexOf(':');
            if (colon >= 0 && colon == host.lastIndexOf(':')) {
                host = host.substring(0, colon);
            }
        }
        while (host.endsWith(".")) {
            host = host.substring(0, host.length() - 1);
        }
        return host;
    }
}
