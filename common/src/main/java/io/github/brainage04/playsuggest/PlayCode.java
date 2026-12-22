package io.github.brainage04.playsuggest;

import java.util.Locale;

/** Java 8 code, because the 1.8.9 build compiles this file too. */
public final class PlayCode {
    private final String code;
    private final String name;
    private final String searchName;

    PlayCode(final String code, final String name) {
        this.code = code;
        this.name = name;
        this.searchName = name.toLowerCase(Locale.ROOT);
    }

    public String code() {
        return this.code;
    }

    public String name() {
        return this.name;
    }

    boolean matches(final String query) {
        return this.code.contains(query) || this.searchName.contains(query);
    }
}
