package io.github.brainage04.playsuggest.legacy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class PlayCompletionTest {
    @Test
    void matchesPrefixesAndSubstringsInCodesAndNamesCaseInsensitively() throws Exception {
        PlayCatalogue catalogue = PlayCatalogue.bundled();
        for (PlayCode entry : PlayCompletion.filter(catalogue, "bedwars_eight")) {
            assertTrue(entry.code().startsWith("bedwars_eight"));
        }
        assertTrue(contains(PlayCompletion.filter(catalogue, "BrIdGe"), "duels_bridge_duel"));
        assertTrue(contains(PlayCompletion.filter(catalogue, "Blocking"), "arcade_day_one"));
        assertEquals(178, PlayCompletion.filter(catalogue, "").size());
        assertTrue(PlayCompletion.filter(catalogue, "does_not_exist").isEmpty());
    }

    @Test
    void onlyFirstPlayArgumentIsHandled() {
        assertTrue(PlayCompletion.isPlayArgument("/play ", 6));
        assertTrue(PlayCompletion.isPlayArgument("/play bri", 9));
        for (String input : Arrays.asList(
                "/play", "/player bri", "/say bri", "play bri", "/play bri more", "/lobby bri")) {
            assertFalse(PlayCompletion.isPlayArgument(input, input.length()), input);
        }
        assertFalse(PlayCompletion.isPlayArgument("/play bri", 4));
        assertFalse(PlayCompletion.isPlayArgument("/play bri", 99));
    }

    @Test
    void appendsContainsMatchesAfterTheServerEntries() throws Exception {
        PlayCompletion.Result result = merge(new String[] {"bridge_server"}, "/play bri", 9);
        List<String> entries = Arrays.asList(result.entries());
        assertEquals("bridge_server", entries.get(0));
        assertTrue(entries.contains("duels_bridge_duel"));
        assertTrue(contains(result.added(), "duels_bridge_duel"));
    }

    @Test
    void duplicateServerEntryIsNotRepeatedEvenWithColourCodes() throws Exception {
        PlayCompletion.Result result =
                merge(new String[] {"\u00a77duels_bridge_duel\u00a7r"}, "/play bri", 9);
        long count = Arrays.stream(result.entries())
                .filter(entry -> entry.replace("\u00a77", "").replace("\u00a7r", "")
                        .equals("duels_bridge_duel"))
                .count();
        assertEquals(1, count);
        assertFalse(contains(result.added(), "duels_bridge_duel"));
    }

    @Test
    void unrelatedCommandsUnlistedServersAndNoMatchesAreReturnedUntouched() throws Exception {
        String[] server = new String[] {"bridge_server"};
        assertSame(server, merge(server, "/say bri", 8).entries());
        assertSame(server, merge(server, "/play impossible_code", 21).entries());
        assertSame(
                server,
                PlayCompletion.merge(
                                server, "/play bri", 9, defaults(), "localhost")
                        .entries());
        assertSame(
                server, PlayCompletion.merge(server, "/play bri", 9, defaults(), null).entries());
    }

    @Test
    void cursorOnlyCoversTheArgumentBeforeIt() throws Exception {
        PlayCompletion.Result result = merge(new String[] {}, "/play bri suffix", 9);
        assertTrue(contains(result.added(), "duels_bridge_duel"));
        assertEquals(0, merge(new String[] {}, "/play bri suffix", 14).entries().length);
    }

    private static PlayCompletion.Result merge(String[] server, String input, int cursor)
            throws IOException {
        return PlayCompletion.merge(server, input, cursor, defaults(), "mc.hypixel.net");
    }

    private static PlaySuggestSettings defaults() throws IOException {
        return PlaySuggestSettings.defaults(PlayCatalogue.bundled());
    }

    private static boolean contains(List<PlayCode> entries, String code) {
        for (PlayCode entry : entries) {
            if (entry.code().equals(code)) return true;
        }
        return false;
    }
}
