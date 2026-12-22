package io.github.brainage04.playsuggest;

import java.util.Locale;

public record PlayCode(String code, String name, String searchName) {
    public PlayCode(final String code, final String name) {
        this(code, name, name.toLowerCase(Locale.ROOT));
    }

    public boolean matches(final String query) {
        return this.code.contains(query) || this.searchName.contains(query);
    }
}
