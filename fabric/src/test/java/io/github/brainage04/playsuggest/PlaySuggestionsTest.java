package io.github.brainage04.playsuggest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.brigadier.LiteralMessage;
import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import java.util.List;
import org.junit.jupiter.api.Test;

class PlaySuggestionsTest {
    @Test
    void appendsContainsMatchesWithTooltipsAndPreservesServerSuggestions() {
        final String input = "/play bri";
        final Suggestion original =
                new Suggestion(
                        StringRange.between(6, 9),
                        "bridge_server",
                        new LiteralMessage("Server choice"));
        final Suggestions server = new Suggestions(StringRange.between(6, 9), List.of(original));
        final Suggestions merged =
                PlaySuggestions.add(server, input, input.length(), PlayCatalogue.bundled());
        assertTrue(merged.getList().contains(original));
        final Suggestion bridge =
                merged.getList().stream()
                        .filter(s -> s.getText().equals("duels_bridge_duel"))
                        .findFirst()
                        .orElseThrow();
        assertEquals("The Bridge Duel", bridge.getTooltip().getString());
        assertEquals("/play duels_bridge_duel", bridge.apply(input));
        assertEquals("/play bri", input);
    }

    @Test
    void duplicateServerEntryIsNotRepeatedOrChanged() {
        final String input = "/play bri";
        final Suggestion original =
                new Suggestion(
                        StringRange.between(6, 9),
                        "duels_bridge_duel",
                        new LiteralMessage("Server tooltip"));
        final Suggestions server = new Suggestions(StringRange.between(6, 9), List.of(original));
        final Suggestions merged = PlaySuggestions.add(server, input, 9, PlayCatalogue.bundled());
        assertEquals(
                1,
                merged.getList().stream()
                        .filter(s -> s.getText().equals("duels_bridge_duel"))
                        .count());
        assertTrue(merged.getList().contains(original));
    }

    @Test
    void entirelyRedundantMatchesDoNotReorderTheServerChoices() {
        final String input = "/play duels_bridge_duel";
        final StringRange range = StringRange.between(6, input.length());
        final Suggestion first = new Suggestion(range, "priority_choice");
        final Suggestion match =
                new Suggestion(range, "duels_bridge_duel", new LiteralMessage("Server tooltip"));
        final Suggestions server = new Suggestions(range, List.of(first, match));
        final Suggestions merged =
                PlaySuggestions.add(server, input, input.length(), PlayCatalogue.bundled());
        assertEquals(List.of(first, match), merged.getList());
    }

    @Test
    void unrelatedOrUnmatchedResultsAreReturnedUntouched() {
        final Suggestions server = Suggestions.empty().join();
        final PlayCatalogue catalogue = PlayCatalogue.bundled();
        assertSame(server, PlaySuggestions.add(server, "/say bri", 8, catalogue));
        assertSame(server, PlaySuggestions.add(server, "/play impossible_code", 21, catalogue));
    }

    @Test
    void cursorReplacementPreservesTextAfterTheCursor() {
        final String input = "/play bri suffix";
        final Suggestions suggestions =
                PlaySuggestions.add(Suggestions.empty().join(), input, 9, PlayCatalogue.bundled());
        final Suggestion bridge =
                suggestions.getList().stream()
                        .filter(s -> s.getText().equals("duels_bridge_duel"))
                        .findFirst()
                        .orElseThrow();
        assertEquals("/play duels_bridge_duel suffix", bridge.apply(input));
    }
}
