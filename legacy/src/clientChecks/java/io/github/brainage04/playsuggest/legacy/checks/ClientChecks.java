package io.github.brainage04.playsuggest.legacy.checks;

import io.github.brainage04.playsuggest.PlayCatalogue;
import io.github.brainage04.playsuggest.legacy.PlaySuggestLegacy;
import java.io.File;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.util.ChatComponentText;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * A test-only Forge mod, passed with {@code --mods} by {@code runClientChecks} and never
 * part of the release jar. It drives the real mixin on a real GuiChat in the main menu,
 * with a stubbed server address and a stubbed completion response, because 1.8.9 has no
 * GameTest framework and no public server is contacted.
 */
@Mod(
        modid = "playsuggest_client_checks",
        name = "PlaySuggest client checks",
        version = "test",
        clientSideOnly = true,
        dependencies = "required-after:playsuggest")
public final class ClientChecks {
    private static final class SubclassedChat extends GuiChat {}

    private int stage;
    private int ticks;
    private final List<String> passed = new ArrayList<>();

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || stage < 0) return;
        Minecraft minecraft = Minecraft.getMinecraft();
        try {
            if (++ticks > 2400) throw new AssertionError("timed out at stage " + stage);
            if (stage == 0 && minecraft.currentScreen instanceof GuiMainMenu) {
                checks(minecraft);
                stage = -1;
                StringBuilder result = new StringBuilder("PASS (" + passed.size() + " checks)");
                for (String line : passed) result.append('\n').append(line);
                write(minecraft, result.toString());
                minecraft.shutdown();
            }
        } catch (Throwable failure) {
            stage = -1;
            failure.printStackTrace();
            write(minecraft, "FAIL\n" + failure);
            minecraft.shutdown();
        }
    }

    private void checks(Minecraft minecraft) throws Exception {
        File config = PlaySuggestLegacy.configFile();
        check(config.isFile(), "configuration is not created at " + config);
        check(read(config).contains("\"hypixel.net\""), "default allowlist is missing");
        pass("configuration file");

        ServerData saved = minecraft.getCurrentServerData();
        set(minecraft, "currentServerData", new ServerData("Hypixel", "mc.hypixel.net", false));
        GuiChat subclassed = new SubclassedChat();
        minecraft.displayGuiScreen(subclassed);
        check(minecraft.currentScreen == subclassed, "subclassed chat screen did not open");
        input(subclassed).setText("/play bri");
        set(subclassed, "waitingOnAutocomplete", true);
        subclassed.onAutocompleteResponse(new String[] {"bridge_server"});
        check(
                found(subclassed).contains("duels_bridge_duel"),
                "a GuiChat subclass was not merged");
        pass("a GuiChat subclass is merged");

        GuiChat chat = new GuiChat();
        minecraft.displayGuiScreen(chat);
        check(minecraft.currentScreen == chat, "chat screen did not open");
        GuiTextField input = input(chat);

        set(minecraft, "currentServerData", new ServerData("Hypixel", "mc.hypixel.net", false));
        input.setText("/play bri");
        set(chat, "waitingOnAutocomplete", true);
        chat.onAutocompleteResponse(new String[] {"bridge_server"});
        List<String> found = found(chat);
        check(found.contains("bridge_server"), "server entry was lost");
        check(found.contains("duels_bridge_duel"), "bundled queue was not added");
        pass("server response merged with duels_bridge_duel");

        checkNamedList(lastChatLine(minecraft));
        chat.autocompletePlayerNames();
        checkNamedList(lastChatLine(minecraft));
        pass("completion list line names the added queue, also when Tab is pressed again");

        set(minecraft, "currentServerData", saved);
        input.setText("/play bri");
        set(chat, "waitingOnAutocomplete", true);
        chat.onAutocompleteResponse(new String[] {"bridge_server"});
        check(!found(chat).contains("duels_bridge_duel"), "singleplayer was augmented");
        pass("singleplayer is untouched");

        set(minecraft, "currentServerData", new ServerData("Hypixel", "mc.hypixel.net", false));
        input.setText("/say bri");
        set(chat, "waitingOnAutocomplete", true);
        chat.onAutocompleteResponse(new String[] {"bridge_server"});
        check(!found(chat).contains("duels_bridge_duel"), "unrelated command was augmented");
        pass("unrelated commands are untouched");

        // A response that vanilla ignores prints no list, so the added codes must not be
        // spent on a chat line that arrives later.
        input.setText("/play bri");
        set(chat, "waitingOnAutocomplete", false);
        chat.onAutocompleteResponse(new String[] {"bridge_server"});
        String first = PlayCatalogue.bundled().matching("/play bri", 9).get(0).code();
        String later = "Try " + first + " after the game";
        minecraft.ingameGUI.getChatGUI().printChatMessage(new ChatComponentText(later));
        String shown = lastChatLine(minecraft);
        check(later.equals(shown), "an unrelated chat line was annotated: " + shown);
        pass("an ignored response does not annotate a later chat line");

        set(minecraft, "currentServerData", saved);
        minecraft.displayGuiScreen(null);
    }

    private static void checkNamedList(String printed) {
        check(
                printed.contains("bridge_server, ")
                        && printed.contains("The Bridge Duel (duels_bridge_duel)")
                        && printed.split("duels_bridge_duel", -1).length == 2,
                "list line does not name the added queue once: " + printed);
    }

    private static GuiTextField input(GuiChat chat) throws Exception {
        Field field = GuiChat.class.getDeclaredField("inputField");
        field.setAccessible(true);
        return (GuiTextField) field.get(chat);
    }

    @SuppressWarnings("unchecked")
    private static List<String> found(GuiChat chat) throws Exception {
        Field field = GuiChat.class.getDeclaredField("foundPlayerNames");
        field.setAccessible(true);
        return new ArrayList<>((List<String>) field.get(chat));
    }

    private static String lastChatLine(Minecraft minecraft) throws Exception {
        GuiNewChat chat = minecraft.ingameGUI.getChatGUI();
        Field field = GuiNewChat.class.getDeclaredField("chatLines");
        field.setAccessible(true);
        @SuppressWarnings("unchecked")
        List<ChatLine> lines = (List<ChatLine>) field.get(chat);
        return lines.isEmpty() ? "" : lines.get(0).getChatComponent().getUnformattedText();
    }

    private static void set(Object target, String name, Object value) throws Exception {
        for (Class<?> type = target.getClass(); type != null; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                field.set(target, value);
                return;
            } catch (NoSuchFieldException exception) {
                // Look in the superclass.
            }
        }
        throw new NoSuchFieldException(name);
    }

    private void pass(String name) {
        passed.add(name);
        System.out.println("CLIENT CHECK PASS: " + name);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static String read(File file) throws Exception {
        return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
    }

    private static void write(Minecraft minecraft, String text) {
        try {
            Files.write(
                    new File(minecraft.mcDataDir, "result.txt").toPath(),
                    text.getBytes(StandardCharsets.UTF_8));
        } catch (Exception exception) {
            throw new IllegalStateException("Cannot write the client check result", exception);
        }
    }
}
