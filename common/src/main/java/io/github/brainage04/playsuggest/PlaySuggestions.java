package io.github.brainage04.playsuggest;

import com.mojang.brigadier.LiteralMessage;
import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Works on suggestion results only, never on a dispatcher or on outgoing commands. */
public final class PlaySuggestions {
    private static final String PLAY_PREFIX = "/play ";

    private PlaySuggestions() {}

    public static List<PlayCode> filter(final PlayCatalogue catalogue, final String query) {
        final String needle = query.toLowerCase(Locale.ROOT);
        final List<PlayCode> matches = new ArrayList<>();
        for (PlayCode entry : catalogue.entries()) {
            if (entry.matches(needle)) {
                matches.add(entry);
            }
        }
        return matches;
    }

    public static boolean isPlayArgument(final String input, final int cursor) {
        if (!input.startsWith(PLAY_PREFIX)
                || cursor < PLAY_PREFIX.length()
                || cursor > input.length()) {
            return false;
        }
        for (int index = PLAY_PREFIX.length(); index < cursor; index++) {
            if (Character.isWhitespace(input.charAt(index))) {
                return false;
            }
        }
        return true;
    }

    public static Suggestions add(
            final Suggestions server,
            final String input,
            final int cursor,
            final PlayCatalogue catalogue) {
        if (!isPlayArgument(input, cursor)) {
            return server;
        }
        final List<PlayCode> matches =
                filter(catalogue, input.substring(PLAY_PREFIX.length(), cursor));
        if (matches.isEmpty()) {
            return server;
        }
        final List<Suggestion> combined = new ArrayList<>(server.getList());
        final Set<String> existing = new HashSet<>();
        for (Suggestion suggestion : server.getList()) {
            existing.add(suggestion.apply(input));
        }
        final StringRange range = StringRange.between(PLAY_PREFIX.length(), cursor);
        for (PlayCode entry : matches) {
            final Suggestion suggestion =
                    new Suggestion(range, entry.code(), new LiteralMessage(entry.name()));
            if (existing.add(suggestion.apply(input))) {
                combined.add(suggestion);
            }
        }
        return Suggestions.create(input, combined);
    }
}
