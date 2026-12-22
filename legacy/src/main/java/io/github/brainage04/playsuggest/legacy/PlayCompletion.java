package io.github.brainage04.playsuggest.legacy;

import io.github.brainage04.playsuggest.PlayCode;
import io.github.brainage04.playsuggest.PlaySuggestSettings;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/** Merges queue codes into a server tab-completion response; never touches the send path. */
public final class PlayCompletion {
    private static final Pattern FORMATTING = Pattern.compile("\u00a7.");

    private PlayCompletion() {}

    public static Result merge(
            String[] server,
            String input,
            int cursor,
            PlaySuggestSettings settings,
            String currentServer) {
        if (!settings.allows(currentServer)) return new Result(server, Collections.emptyList());
        List<PlayCode> matches = settings.catalogue().matching(input, cursor);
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
