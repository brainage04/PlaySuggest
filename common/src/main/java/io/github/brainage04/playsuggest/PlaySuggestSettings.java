package io.github.brainage04.playsuggest;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * The config file. Java 8 code with log4j and only Gson 2.2.4, because the 1.8.9 build compiles
 * this file too and that game has no slf4j.
 */
public final class PlaySuggestSettings {
    private static final Logger LOGGER = LogManager.getLogger("playsuggest");
    private static final Gson GSON =
            new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final PlayCatalogue BUNDLED = PlayCatalogue.bundled();
    public static final PlaySuggestSettings DEFAULTS = new PlaySuggestSettings(new Document());

    private final Document document;
    private final List<String> hosts = new ArrayList<>();
    private final PlayCatalogue catalogue;

    private PlaySuggestSettings(final Document document) {
        this.document = document;
        for (String server : document.servers) {
            if (!PlayCatalogue.strip(server).isEmpty()) {
                this.hosts.add(host(server));
            }
        }
        final Map<String, String> overrides = new LinkedHashMap<>();
        document.queues.forEach(
                (code, name) -> {
                    if (PlayCatalogue.isValidEntry(code, name)) {
                        overrides.put(code, name);
                    } else {
                        LOGGER.warn(
                                "Skipping {} in the config: codes use a-z, 0-9 and _ and names cannot be blank",
                                code);
                    }
                });
        this.catalogue = BUNDLED.override(overrides);
    }

    /** Reads the file, or writes the defaults when it is missing. */
    public static PlaySuggestSettings read(final Path path) throws IOException {
        if (!Files.exists(path)) {
            DEFAULTS.save(path);
            return DEFAULTS;
        }
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            return new PlaySuggestSettings(parse(GSON.fromJson(reader, JsonObject.class)));
        } catch (JsonParseException malformed) {
            throw new IOException(malformed.getMessage(), malformed);
        }
    }

    /** Returns the current settings when the file cannot be read, and leaves the file as it is. */
    public static PlaySuggestSettings load(final Path path, final PlaySuggestSettings current) {
        try {
            return read(path);
        } catch (IOException exception) {
            LOGGER.error(
                    "Cannot read {}, so the settings stay as they are: {}",
                    path,
                    exception.toString());
            return current;
        }
    }

    public void save(final Path path) throws IOException {
        Files.createDirectories(path.getParent());
        Files.write(path, (GSON.toJson(this.document) + "\n").getBytes(StandardCharsets.UTF_8));
    }

    public List<String> servers() {
        return this.document.servers;
    }

    public Map<String, String> queues() {
        return this.document.queues;
    }

    public PlaySuggestSettings withServers(final Consumer<List<String>> edit) {
        final Document changed = this.document.copy();
        edit.accept(changed.servers);
        return new PlaySuggestSettings(changed);
    }

    public PlaySuggestSettings withQueue(final String code, final String name) {
        final Document changed = this.document.copy();
        changed.queues.put(code, name);
        return new PlaySuggestSettings(changed);
    }

    public PlaySuggestSettings withoutQueue(final String code) {
        final Document changed = this.document.copy();
        changed.queues.remove(code);
        return new PlaySuggestSettings(changed);
    }

    private static Document parse(final JsonObject object) {
        if (object == null) {
            throw new JsonParseException("the file is empty");
        }
        for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
            if (!Document.KEYS.contains(entry.getKey())) {
                throw new JsonParseException("unknown setting " + entry.getKey());
            }
        }
        final Document document = GSON.fromJson(object, Document.class);
        if (document.servers == null
                || document.servers.contains(null)
                || document.queues == null
                || document.queues.containsValue(null)) {
            throw new JsonParseException("null is not a setting");
        }
        return document;
    }

    public PlayCatalogue catalogue() {
        return this.catalogue;
    }

    public boolean allows(final String address) {
        if (address == null) {
            return false;
        }
        final String candidate = host(address);
        for (String allowed : this.hosts) {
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

    private static final class Document {
        static final List<String> KEYS = Arrays.asList("servers", "queues");

        List<String> servers = Arrays.asList("hypixel.net", "*.hypixel.net");
        Map<String, String> queues = new LinkedHashMap<>();

        Document copy() {
            final Document copy = new Document();
            copy.servers = new ArrayList<>(this.servers);
            copy.queues = new LinkedHashMap<>(this.queues);
            return copy;
        }
    }
}
