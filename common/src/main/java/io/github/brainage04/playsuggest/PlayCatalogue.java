package io.github.brainage04.playsuggest;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Pattern;

public final class PlayCatalogue {
    private static final Pattern CODE = Pattern.compile("[a-z0-9_]+");
    private final List<PlayCode> entries;

    private PlayCatalogue(final Map<String, String> names) {
        final List<PlayCode> sorted = new ArrayList<>(names.size());
        names.forEach(
                (code, name) -> {
                    if (!isValidEntry(code, name)) {
                        throw new IllegalArgumentException("Invalid /play entry: " + code);
                    }
                    sorted.add(new PlayCode(code, name.strip()));
                });
        sorted.sort(Comparator.comparing(PlayCode::code));
        this.entries = List.copyOf(sorted);
    }

    public static boolean isValidEntry(final String code, final String name) {
        return CODE.matcher(code).matches() && name != null && !name.isBlank();
    }

    public static PlayCatalogue bundled() throws IOException {
        final InputStream stream =
                PlayCatalogue.class.getResourceAsStream("/playsuggest-codes.properties");
        if (stream == null) {
            throw new IOException("Missing bundled /play catalogue");
        }
        try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return load(reader);
        }
    }

    public static PlayCatalogue load(final Reader reader) throws IOException {
        final Properties properties = new Properties();
        properties.load(reader);
        final Map<String, String> names = new LinkedHashMap<>();
        properties.forEach((code, name) -> names.put((String) code, (String) name));
        return new PlayCatalogue(names);
    }

    public PlayCatalogue override(final Map<String, String> overrides) {
        final Map<String, String> names = new LinkedHashMap<>();
        this.entries.forEach(entry -> names.put(entry.code(), entry.name()));
        names.putAll(overrides);
        return new PlayCatalogue(names);
    }

    public List<PlayCode> entries() {
        return this.entries;
    }
}
