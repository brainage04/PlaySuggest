package io.github.brainage04.playsuggest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
    void matchesPrefixesAndSubstringsInCodesAndNamesCaseInsensitively() throws Exception {
        final PlayCatalogue catalogue = PlayCatalogue.bundled();
        assertTrue(
                PlaySuggestions.filter(catalogue, "bedwars_eight").stream()
                        .allMatch(entry -> entry.code().startsWith("bedwars_eight")));
        assertTrue(
                PlaySuggestions.filter(catalogue, "BrIdGe").stream()
                        .anyMatch(entry -> entry.code().equals("duels_bridge_duel")));
        assertTrue(
                PlaySuggestions.filter(catalogue, "Blocking").stream()
                        .anyMatch(entry -> entry.code().equals("arcade_day_one")));
        assertEquals(178, PlaySuggestions.filter(catalogue, "").size());
        assertTrue(PlaySuggestions.filter(catalogue, "does_not_exist").isEmpty());
    }

    @Test
    void onlyFirstPlayArgumentIsHandled() {
        assertTrue(PlaySuggestions.isPlayArgument("/play ", 6));
        assertTrue(PlaySuggestions.isPlayArgument("/play bri", 9));
        for (String input :
                List.of(
                        "/play",
                        "/player bri",
                        "/say bri",
                        "play bri",
                        "/play bri more",
                        "/lobby bri")) {
            assertFalse(PlaySuggestions.isPlayArgument(input, input.length()), input);
        }
        assertFalse(PlaySuggestions.isPlayArgument("/play bri", 4));
        assertFalse(PlaySuggestions.isPlayArgument("/play bri", 99));
    }

    @Test
    void appendsContainsMatchesWithTooltipsAndPreservesServerSuggestions() throws Exception {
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
    void duplicateServerEntryIsNotRepeatedOrChanged() throws Exception {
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
    void unrelatedOrUnmatchedResultsAreReturnedUntouched() throws Exception {
        final Suggestions server = Suggestions.empty().join();
        final PlayCatalogue catalogue = PlayCatalogue.bundled();
        assertSame(server, PlaySuggestions.add(server, "/say bri", 8, catalogue));
        assertSame(server, PlaySuggestions.add(server, "/play impossible_code", 21, catalogue));
    }

    @Test
    void cursorReplacementPreservesTextAfterTheCursor() throws Exception {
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
