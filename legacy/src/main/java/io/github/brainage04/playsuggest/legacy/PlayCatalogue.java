package io.github.brainage04.playsuggest.legacy;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Pattern;

public final class PlayCatalogue {
    private static final Pattern CODE = Pattern.compile("[a-z0-9_]+");
    private final List<PlayCode> entries;

    private PlayCatalogue(Map<String, String> names) {
        List<PlayCode> sorted = new ArrayList<>(names.size());
        for (Map.Entry<String, String> entry : names.entrySet()) {
            String code = entry.getKey();
            String name = entry.getValue();
            if (!isValidEntry(code, name)) {
                throw new IllegalArgumentException("Invalid /play entry: " + code);
            }
            sorted.add(new PlayCode(code, name.trim()));
        }
        sorted.sort(Comparator.comparing(PlayCode::code));
        entries = Collections.unmodifiableList(sorted);
    }

    public static boolean isValidEntry(String code, String name) {
        return CODE.matcher(code).matches() && name != null && !name.trim().isEmpty();
    }

    public static PlayCatalogue bundled() throws IOException {
        try (InputStream stream = PlayCatalogue.class.getResourceAsStream("/playsuggest-codes.properties")) {
            if (stream == null) throw new IOException("Missing bundled /play catalogue");
            try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                return load(reader);
            }
        }
    }

    public static PlayCatalogue load(Reader reader) throws IOException {
        Properties properties = new Properties();
        properties.load(reader);
        Map<String, String> names = new LinkedHashMap<>();
        for (String code : properties.stringPropertyNames()) {
            names.put(code, properties.getProperty(code));
        }
        return new PlayCatalogue(names);
    }

    public PlayCatalogue override(Map<String, String> overrides) {
        Map<String, String> names = new LinkedHashMap<>();
        for (PlayCode entry : entries) {
            names.put(entry.code(), entry.name());
        }
        names.putAll(overrides);
        return new PlayCatalogue(names);
    }

    public List<PlayCode> entries() {
        return entries;
    }
}
