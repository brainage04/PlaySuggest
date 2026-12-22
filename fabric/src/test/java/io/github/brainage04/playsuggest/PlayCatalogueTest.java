package io.github.brainage04.playsuggest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.StringReader;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class PlayCatalogueTest {
    private static final int BUNDLED_CODES = 178;
    private static final PlayCatalogue BUNDLED = PlayCatalogue.bundled();

    @ParameterizedTest
    @CsvSource({
        "bedwars_eight_one, Bed Wars Solo",
        "duels_bridge_duel, The Bridge Duel",
        "mini_normal, SkyWars: Mini",
        "bedwars_two_one_duels, Bed Wars Duel"
    })
    void bundledCodesHaveTheirMenuNames(final String code, final String name) {
        assertEquals(name, BUNDLED.entries().get(code).name());
    }

    @Test
    void bundledNamesAreFinished() {
        assertEquals(BUNDLED_CODES, BUNDLED.entries().size());
        assertTrue(
                BUNDLED.entries().values().stream()
                        .noneMatch(
                                entry ->
                                        entry.name().contains("UNVERIFIED")
                                                || entry.name().contains("BedWars")));
    }

    @ParameterizedTest
    @CsvSource({
        "BrIdGe, duels_bridge_duel",
        "Blocking, arcade_day_one",
        "eight_o, bedwars_eight_one"
    })
    void searchesCodesAndNamesIgnoringCase(final String query, final String expected) {
        assertTrue(codes("/play " + query).contains(expected));
    }

    @Test
    void searchNarrowsWithTheQuery() {
        assertEquals(BUNDLED_CODES, codes("/play ").size());
        assertTrue(
                codes("/play bedwars_eight").stream()
                        .allMatch(code -> code.startsWith("bedwars_eight")));
        assertEquals(codes("/play bri"), codes("/play bri suffix", 9));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "/play",
                "/player bri",
                "/say bri",
                "play bri",
                "/play bri more",
                "/play Bed Wars",
                "/play does_not_exist",
                "/lobby bri"
            })
    void otherInputHasNoMatches(final String input) {
        assertEquals(List.of(), codes(input));
    }

    @Test
    void cursorOutsideTheArgumentHasNoMatches() {
        assertEquals(List.of(), codes("/play bri", 4));
        assertEquals(List.of(), codes("/play bri", 99));
    }

    @Test
    void userEntriesAddAndOverrideWithoutChangingTheBase() throws IOException {
        final PlayCatalogue original =
                PlayCatalogue.load(new StringReader("# source\none=Café\ntwo=Second\n"));
        final PlayCatalogue changed =
                original.override(Map.of("one", "Replacement", "three", "New"));
        assertEquals(3, changed.entries().size());
        assertEquals("Replacement", changed.entries().get("one").name());
        assertEquals("Café", original.entries().get("one").name());
    }

    @ParameterizedTest
    @ValueSource(strings = {"bad-code=Name", "empty= ", "empty=\u2003"})
    void rejectsInvalidCodesAndBlankNames(final String line) {
        assertThrows(
                IllegalArgumentException.class, () -> PlayCatalogue.load(new StringReader(line)));
    }

    private static List<String> codes(final String input) {
        return codes(input, input.length());
    }

    private static List<String> codes(final String input, final int cursor) {
        return BUNDLED.matching(input, cursor).stream().map(PlayCode::code).toList();
    }
}
