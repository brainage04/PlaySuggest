package io.github.brainage04.playsuggest;

import java.io.IOException;
import java.io.InputStreamReader;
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
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * The config file. Java 8 code with log4j, because the 1.8.9 build compiles this file too and that
 * game has no slf4j.
 */
public final class PlaySuggestSettings {
    private static final Logger LOGGER = LogManager.getLogger("playsuggest");
    private static final PlayCatalogue BUNDLED = PlayCatalogue.bundled();
    private static final String CODE_KEY_PREFIX = "play.";
    private static final String DEFAULT_SERVERS = "hypixel.net,*.hypixel.net";
    private static final String DEFAULT_CONFIG =
            "# Allowed server hosts, comma-separated. *.example.net matches subdomains only.\n"
                    + "# Ports are ignored. An empty list disables the mod. Changes apply on reconnect.\n"
                    + "servers="
                    + DEFAULT_SERVERS
                    + "\n"
                    + "# Add a queue or override a bundled name with play.CODE=Human name, for example:\n"
                    + "# play.bedwars_eight_one=Bed Wars Solo\n";

    private final List<String> servers = new ArrayList<>();
    private final PlayCatalogue catalogue;

    public PlaySuggestSettings(final Properties config) {
        for (String server : config.getProperty("servers", DEFAULT_SERVERS).split(",")) {
            if (!PlayCatalogue.strip(server).isEmpty()) {
                this.servers.add(host(server));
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
                        "Skipping {} in the config: codes use a-z, 0-9 and _ and names cannot be blank",
                        key);
            }
        }
        this.catalogue = BUNDLED.override(overrides);
    }

    /** Reads the config file and creates it first if it is missing. */
    public static PlaySuggestSettings load(final Path path) {
        final Properties config = new Properties();
        try {
            if (!Files.exists(path)) {
                Files.createDirectories(path.getParent());
                Files.write(path, DEFAULT_CONFIG.getBytes(StandardCharsets.UTF_8));
            }
            try (Reader reader = new InputStreamReader(Files.newInputStream(path), StandardCharsets.UTF_8)) {
                config.load(reader);
            }
        } catch (IOException | IllegalArgumentException exception) {
            LOGGER.error("Cannot read {}; using bundled defaults until reconnect", path, exception);
            config.clear();
        }
        return new PlaySuggestSettings(config);
    }

    public PlayCatalogue catalogue() {
        return this.catalogue;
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
        String host = PlayCatalogue.strip(address).toLowerCase(Locale.ROOT);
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
