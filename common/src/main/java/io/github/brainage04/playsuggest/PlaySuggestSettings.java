package io.github.brainage04.playsuggest;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
        if (Files.notExists(path)) {
            DEFAULTS.save(path);
            return DEFAULTS;
        }
        // Gson.fromJson takes text without quotes. The adapter does not.
        try (JsonReader reader =
                new JsonReader(Files.newBufferedReader(path, StandardCharsets.UTF_8))) {
            final JsonElement file = GSON.getAdapter(JsonElement.class).read(reader);
            if (reader.peek() != JsonToken.END_DOCUMENT) {
                throw new JsonParseException("there is text after the settings");
            }
            return new PlaySuggestSettings(parse(file));
        } catch (JsonParseException | NumberFormatException malformed) {
            // Gson 2.2.4 throws the second for a broken Unicode escape.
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
                    oneLine(exception));
            return current;
        }
    }

    static String oneLine(final Exception exception) {
        return exception.toString().replaceAll("\\s+", " ");
    }

    public void save(final Path path) throws IOException {
        final Path directory = Files.createDirectories(path.toAbsolutePath().getParent());
        // Two clients can share a config directory. Never move another writer's partial file.
        final Path complete = Files.createTempFile(directory, path.getFileName() + ".", ".tmp");
        try {
            Files.write(
                    complete, (GSON.toJson(this.document) + "\n").getBytes(StandardCharsets.UTF_8));
            Files.move(complete, path, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(complete);
        }
    }

    public List<String> servers() {
        return this.document.servers;
    }

    public Map<String, String> queues() {
        return this.document.queues;
    }

    PlaySuggestSettings withServer(final String address, final boolean add) {
        final String key = host(address);
        // Compare the rules themselves, not allows(): a wildcard and an exact host are
        // independently removable even when both happen to match the same server.
        if (this.hosts.contains(key) == add) {
            return this;
        }
        final Document changed = this.document.copy();
        if (add) {
            changed.servers.add(PlayCatalogue.strip(address));
        } else {
            changed.servers.removeIf(entry -> host(entry).equals(key));
        }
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

    // Checked by hand, because Gson reads false as "false" and a list of pairs as a map.
    private static Document parse(final JsonElement file) {
        if (!file.isJsonObject()) {
            throw new JsonParseException("the file is not a JSON object");
        }
        final Document document = new Document();
        for (Map.Entry<String, JsonElement> entry : file.getAsJsonObject().entrySet()) {
            final JsonElement value = entry.getValue();
            if (entry.getKey().equals("servers") && value.isJsonArray()) {
                document.servers = new ArrayList<>();
                for (JsonElement server : value.getAsJsonArray()) {
                    document.servers.add(string(server));
                }
            } else if (entry.getKey().equals("queues") && value.isJsonObject()) {
                for (Map.Entry<String, JsonElement> queue : value.getAsJsonObject().entrySet()) {
                    document.queues.put(queue.getKey(), string(queue.getValue()));
                }
            } else {
                throw new JsonParseException("unknown setting or wrong type: " + entry.getKey());
            }
        }
        return document;
    }

    private static String string(final JsonElement element) {
        if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
            return element.getAsString();
        }
        throw new JsonParseException("expected text, not " + element);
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
