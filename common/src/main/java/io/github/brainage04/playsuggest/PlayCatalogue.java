package io.github.brainage04.playsuggest;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.regex.Pattern;

/** The /play queues by code. Java 8 code, because the 1.8.9 build compiles this file too. */
public final class PlayCatalogue {
    private static final String PLAY_PREFIX = "/play ";

    /** Where the queue starts in a chat input that {@link #matching} accepts. */
    public static final int ARGUMENT_START = PLAY_PREFIX.length();

    private static final Pattern CODE = Pattern.compile("[a-z0-9_]+");
    private final Map<String, PlayCode> entries = new TreeMap<>();

    private PlayCatalogue() {}

    public static PlayCatalogue bundled() {
        try (Reader reader =
                new InputStreamReader(
                        PlayCatalogue.class.getResourceAsStream("/playsuggest-codes.properties"),
                        StandardCharsets.UTF_8)) {
            return load(reader);
        } catch (IOException exception) {
            throw new UncheckedIOException(
                    "Cannot load PlaySuggest's bundled catalogue", exception);
        }
    }

    static PlayCatalogue load(final Reader reader) throws IOException {
        final Properties names = new Properties();
        names.load(reader);
        final PlayCatalogue catalogue = new PlayCatalogue();
        names.forEach((code, name) -> catalogue.put((String) code, (String) name));
        return catalogue;
    }

    static boolean isValidEntry(final String code, final String name) {
        return CODE.matcher(code).matches() && !strip(name).isEmpty();
    }

    /** {@code String.strip}, which Java 8 does not have. */
    static String strip(final String text) {
        int start = 0;
        int end = text.length();
        while (start < end && Character.isWhitespace(text.charAt(start))) {
            start++;
        }
        while (start < end && Character.isWhitespace(text.charAt(end - 1))) {
            end--;
        }
        return text.substring(start, end);
    }

    private void put(final String code, final String name) {
        if (!isValidEntry(code, name)) {
            throw new IllegalArgumentException("Invalid /play entry: " + code);
        }
        this.entries.put(code, new PlayCode(code, strip(name)));
    }

    PlayCatalogue override(final Map<String, String> overrides) {
        final PlayCatalogue changed = new PlayCatalogue();
        changed.entries.putAll(this.entries);
        overrides.forEach(changed::put);
        return changed;
    }

    Map<String, PlayCode> entries() {
        return Collections.unmodifiableMap(this.entries);
    }

    /** Whether the cursor is in the queue of a {@code /play} command. */
    public static boolean isPlayArgument(final String input, final int cursor) {
        return input.startsWith(PLAY_PREFIX)
                && cursor >= ARGUMENT_START
                && cursor <= input.length()
                && input.substring(ARGUMENT_START, cursor)
                        .chars()
                        .noneMatch(Character::isWhitespace);
    }

    /**
     * The queues whose code or name contains what is typed between {@code /play } and the cursor.
     * Empty for every other command and once the cursor is past the queue.
     */
    public List<PlayCode> matching(final String input, final int cursor) {
        if (!isPlayArgument(input, cursor)) {
            return Collections.emptyList();
        }
        final String query = input.substring(ARGUMENT_START, cursor).toLowerCase(Locale.ROOT);
        final List<PlayCode> matches = new ArrayList<>();
        for (PlayCode entry : this.entries.values()) {
            if (entry.matches(query)) {
                matches.add(entry);
            }
        }
        return matches;
    }
}
