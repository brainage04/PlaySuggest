package io.github.brainage04.playsuggest;

import com.mojang.brigadier.LiteralMessage;
import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Works on suggestion results only, never on a dispatcher or on outgoing commands. */
final class PlaySuggestions {
    private PlaySuggestions() {}

    static Suggestions add(
            final Suggestions server,
            final String input,
            final int cursor,
            final PlayCatalogue catalogue) {
        final List<PlayCode> matches = catalogue.matching(input, cursor);
        if (matches.isEmpty()) {
            return server;
        }
        final List<Suggestion> combined = new ArrayList<>(server.getList());
        final Set<String> existing = new HashSet<>();
        for (Suggestion suggestion : server.getList()) {
            existing.add(suggestion.apply(input));
        }
        final StringRange range = StringRange.between(PlayCatalogue.ARGUMENT_START, cursor);
        for (PlayCode entry : matches) {
            final Suggestion suggestion =
                    new Suggestion(range, entry.code(), new LiteralMessage(entry.name()));
            if (existing.add(suggestion.apply(input))) {
                combined.add(suggestion);
            }
        }
        // Brigadier re-sorts and expands ranges in create, even if we contributed nothing.
        return combined.size() == server.getList().size()
                ? server
                : Suggestions.create(input, combined);
    }
}
