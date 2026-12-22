package io.github.brainage04.playsuggest.legacy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.brainage04.playsuggest.PlayCode;
import io.github.brainage04.playsuggest.PlaySuggestSettings;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import org.junit.jupiter.api.Test;

class PlayCompletionTest {
    private static final PlaySuggestSettings DEFAULTS = new PlaySuggestSettings(new Properties());

    @Test
    void appendsContainsMatchesAfterTheServerEntries() {
        PlayCompletion.Result result = merge(new String[] {"bridge_server"}, "/play bri", 9);
        List<String> entries = Arrays.asList(result.entries());
        assertEquals("bridge_server", entries.get(0));
        assertTrue(entries.contains("duels_bridge_duel"));
        assertTrue(contains(result.added(), "duels_bridge_duel"));
    }

    @Test
    void duplicateServerEntryIsNotRepeatedEvenWithColourCodes() {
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
    void unrelatedCommandsUnlistedServersAndNoMatchesAreReturnedUntouched() {
        String[] server = new String[] {"bridge_server"};
        assertSame(server, merge(server, "/say bri", 8).entries());
        assertSame(server, merge(server, "/play impossible_code", 21).entries());
        assertSame(
                server,
                PlayCompletion.merge(server, "/play bri", 9, DEFAULTS, "localhost").entries());
        assertSame(
                server, PlayCompletion.merge(server, "/play bri", 9, DEFAULTS, null).entries());
    }

    @Test
    void cursorOnlyCoversTheArgumentBeforeIt() {
        PlayCompletion.Result result = merge(new String[] {}, "/play bri suffix", 9);
        assertTrue(contains(result.added(), "duels_bridge_duel"));
        assertEquals(0, merge(new String[] {}, "/play bri suffix", 14).entries().length);
    }

    private static PlayCompletion.Result merge(String[] server, String input, int cursor) {
        return PlayCompletion.merge(server, input, cursor, DEFAULTS, "mc.hypixel.net");
    }

    private static boolean contains(List<PlayCode> entries, String code) {
        for (PlayCode entry : entries) {
            if (entry.code().equals(code)) return true;
        }
        return false;
    }
}
