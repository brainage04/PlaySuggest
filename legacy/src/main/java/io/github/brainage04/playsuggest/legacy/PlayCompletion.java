package io.github.brainage04.playsuggest.legacy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Merges queue codes into a server tab-completion response; never touches the send path. */
public final class PlayCompletion {
    private static final Pattern FORMATTING = Pattern.compile("\u00a7.");

    private PlayCompletion() {}

    public static boolean isPlayArgument(String input, int cursor) {
        if (!input.startsWith("/play ") || cursor < 6 || cursor > input.length()) return false;
        for (int index = 6; index < cursor; index++) {
            if (Character.isWhitespace(input.charAt(index))) return false;
        }
        return true;
    }

    public static List<PlayCode> filter(PlayCatalogue catalogue, String query) {
        String needle = query.toLowerCase(Locale.ROOT);
        List<PlayCode> matches = new ArrayList<>();
        for (PlayCode entry : catalogue.entries()) {
            if (entry.matches(needle)) matches.add(entry);
        }
        return matches;
    }

    public static Result merge(
            String[] server,
            String input,
            int cursor,
            PlaySuggestSettings settings,
            String currentServer) {
        if (settings == null
                || currentServer == null
                || !settings.allows(currentServer)
                || !isPlayArgument(input, cursor)) return new Result(server, Collections.emptyList());
        List<PlayCode> matches = filter(settings.catalogue(), input.substring(6, cursor));
        if (matches.isEmpty()) return new Result(server, Collections.emptyList());
        Set<String> existing = new HashSet<>();
        for (String entry : server) existing.add(key(entry));
        List<String> combined = new ArrayList<>(Arrays.asList(server));
        List<PlayCode> added = new ArrayList<>();
        for (PlayCode entry : matches) {
            if (existing.add(entry.code())) {
                combined.add(entry.code());
                added.add(entry);
            }
        }
        if (added.isEmpty()) return new Result(server, Collections.emptyList());
        return new Result(combined.toArray(new String[0]), added);
    }

    /** Server entries carry colour codes and, for command names, a leading slash. */
    private static String key(String entry) {
        String plain = FORMATTING.matcher(entry).replaceAll("").trim();
        return plain.startsWith("/") ? plain.substring(1) : plain;
    }

    public static final class Result {
        private final String[] entries;
        private final List<PlayCode> added;

        Result(String[] entries, List<PlayCode> added) {
            this.entries = entries;
            this.added = Collections.unmodifiableList(added);
        }

        public String[] entries() {
            return entries;
        }

        public List<PlayCode> added() {
            return added;
        }
    }
}
