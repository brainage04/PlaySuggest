package io.github.brainage04.playsuggest.legacy;

import java.util.Locale;

public final class PlayCode {
    private final String code;
    private final String name;
    private final String searchName;

    public PlayCode(String code, String name) {
        this.code = code;
        this.name = name;
        this.searchName = name.toLowerCase(Locale.ROOT);
    }

    public String code() {
        return code;
    }

    public String name() {
        return name;
    }

    public boolean matches(String query) {
        return code.contains(query) || searchName.contains(query);
    }
}
