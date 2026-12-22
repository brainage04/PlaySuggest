package io.github.brainage04.playsuggest.legacy;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

/**
 * Finds the chat input field of a {@code GuiChat} screen. The field is looked up by name because a
 * {@code @Shadow} field is not remapped by Essential Loom's annotation processor on 1.8.9; the
 * second name is the production srg name. A chat mod may extend {@code GuiChat}, so the whole
 * class hierarchy is searched, and the result is cached per concrete screen class because the
 * screens that reach the mixin are not always of one class.
 */
final class ChatInputFields {
    private static final String[] NAMES = {"inputField", "field_146415_a"};
    private static final Map<Class<?>, Field> CACHE = new HashMap<>();

    private ChatInputFields() {}

    static synchronized Field of(Class<?> type) {
        Field field = CACHE.get(type);
        if (field == null) {
            field = find(type);
            CACHE.put(type, field);
        }
        return field;
    }

    static Field find(Class<?> type) {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            for (String name : NAMES) {
                try {
                    Field field = current.getDeclaredField(name);
                    field.setAccessible(true);
                    return field;
                } catch (NoSuchFieldException exception) {
                    // Try the next name, then the superclass.
                }
            }
        }
        throw new IllegalStateException("No chat input field on " + type.getName());
    }
}
