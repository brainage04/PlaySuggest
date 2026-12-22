package io.github.brainage04.playsuggest.legacy;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** The same config/playsuggest.properties file and keys as the 26.3 version, parsed in Java 8. */
public final class PlaySuggestSettings {
    private static final Logger LOGGER = LogManager.getLogger("playsuggest");
    private static final String DEFAULT_SERVERS = "hypixel.net,*.hypixel.net";
    private static final String DEFAULT_CONFIG = "# Allowed server hosts, comma-separated. "
            + "*.example.net matches subdomains only.\n"
            + "# Ports are ignored. An empty list disables the mod. Changes apply on reconnect.\n"
            + "servers=" + DEFAULT_SERVERS + "\n"
            + "# Add a queue or override a bundled name with play.CODE=Human name, for example:\n"
            + "# play.bedwars_eight_one=Bed Wars Solo\n";

    private final List<String> servers;
    private final PlayCatalogue catalogue;

    public PlaySuggestSettings(List<String> servers, PlayCatalogue catalogue) {
        this.servers = Collections.unmodifiableList(new ArrayList<>(servers));
        this.catalogue = catalogue;
    }

    public static PlaySuggestSettings defaults(PlayCatalogue catalogue) {
        return new PlaySuggestSettings(Arrays.asList(DEFAULT_SERVERS.split(",")), catalogue);
    }

    public static PlaySuggestSettings load(File path, PlayCatalogue bundled) throws IOException {
        if (!path.isFile()) {
            File parent = path.getParentFile();
            if (parent != null) parent.mkdirs();
            Files.write(path.toPath(), DEFAULT_CONFIG.getBytes(StandardCharsets.UTF_8));
        }
        Properties config = new Properties();
        try (Reader reader = new InputStreamReader(new FileInputStream(path), StandardCharsets.UTF_8)) {
            config.load(reader);
        }
        List<String> servers = new ArrayList<>();
        for (String server : config.getProperty("servers", DEFAULT_SERVERS).split(",")) {
            if (!server.trim().isEmpty()) servers.add(host(server));
        }
        Map<String, String> overrides = new LinkedHashMap<>();
        for (String key : config.stringPropertyNames()) {
            if (!key.startsWith("play.")) continue;
            String code = key.substring(5);
            String name = config.getProperty(key);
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

    public boolean allows(String address) {
        if (address == null) return false;
        String candidate = host(address);
        for (String allowed : servers) {
            if (allowed.startsWith("*.")) {
                String suffix = allowed.substring(1);
                if (candidate.endsWith(suffix) && candidate.length() > suffix.length()) return true;
            } else if (candidate.equals(allowed)) {
                return true;
            }
        }
        return false;
    }

    private static String host(String address) {
        String host = address.trim().toLowerCase(Locale.ROOT);
        if (host.startsWith("[")) {
            int close = host.indexOf(']');
            if (close >= 0) host = host.substring(1, close);
        } else {
            int colon = host.indexOf(':');
            if (colon >= 0 && colon == host.lastIndexOf(':')) host = host.substring(0, colon);
        }
        while (host.endsWith(".")) host = host.substring(0, host.length() - 1);
        return host;
    }

    public PlayCatalogue catalogue() {
        return catalogue;
    }
}
