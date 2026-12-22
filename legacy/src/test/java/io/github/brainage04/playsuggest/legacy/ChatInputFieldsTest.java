package io.github.brainage04.playsuggest.legacy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.Field;
import org.junit.jupiter.api.Test;

class ChatInputFieldsTest {
    static class Screen {
        private Object inputField = "plain";
    }

    static class ChatModScreen extends Screen {}

    static class DeeperChatModScreen extends ChatModScreen {}

    static class SrgScreen {
        private Object field_146415_a = "srg";
    }

    static class ShadowingScreen extends Screen {
        private Object inputField = "own";
    }

    static class Unrelated {}

    @Test
    void findsTheFieldDeclaredOnTheScreenItself() throws Exception {
        Field field = ChatInputFields.of(Screen.class);
        assertEquals("plain", field.get(new Screen()));
    }

    @Test
    void findsTheFieldOnASuperclassOfASubclassedScreen() throws Exception {
        Field field = ChatInputFields.of(DeeperChatModScreen.class);
        assertEquals(Screen.class, field.getDeclaringClass());
        assertEquals("plain", field.get(new DeeperChatModScreen()));
    }

    @Test
    void findsTheProductionName() throws Exception {
        assertEquals("srg", ChatInputFields.of(SrgScreen.class).get(new SrgScreen()));
    }

    @Test
    void prefersTheNearestDeclaration() throws Exception {
        assertEquals("own", ChatInputFields.of(ShadowingScreen.class).get(new ShadowingScreen()));
    }

    @Test
    void cachesPerConcreteClassAndNeverReturnsAnotherClassesField() throws Exception {
        Field base = ChatInputFields.of(Screen.class);
        Field shadow = ChatInputFields.of(ShadowingScreen.class);
        assertNotSame(base, shadow);
        assertSame(base, ChatInputFields.of(Screen.class));
        assertSame(shadow, ChatInputFields.of(ShadowingScreen.class));
        assertEquals("plain", ChatInputFields.of(ChatModScreen.class).get(new ChatModScreen()));
    }

    @Test
    void aClassWithoutTheFieldIsAnError() {
        assertThrows(IllegalStateException.class, () -> ChatInputFields.of(Unrelated.class));
    }
}
