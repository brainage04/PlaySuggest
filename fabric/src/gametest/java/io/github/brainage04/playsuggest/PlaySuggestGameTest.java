package io.github.brainage04.playsuggest;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import io.github.brainage04.minecraftmodconventions.ClientGameTestCommands;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.commands.Commands;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** A fresh, offline local server only. No public server or owner's instance is used. */
@SuppressWarnings("UnstableApiUsage")
public final class PlaySuggestGameTest implements FabricClientGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger(PlaySuggest.MOD_ID);
    private static final AtomicReference<String> RECEIVED = new AtomicReference<>();
    private static final AtomicReference<String> ECHO_RECEIVED = new AtomicReference<>();

    @Override
    public void runTest(final ClientGameTestContext context) {
        final Path config = PlaySuggest.configPath();
        final byte[] before;
        try {
            before = Files.exists(config) ? Files.readAllBytes(config) : null;
            Files.writeString(
                    config,
                    "{\"servers\": [\"localhost\"], \"queues\": {\"custom_local\": \"Custom Local Queue\"}}");
        } catch (IOException exception) {
            throw new AssertionError("Cannot configure isolated local test", exception);
        }
        final Properties properties = ClientGameTestServers.flatServerProperties();
        properties.setProperty("view-distance", "2");
        properties.setProperty("simulation-distance", "2");
        // film-setting: the test opens the suggestion list itself with Tab
        context.runOnClient(client -> client.options.autoSuggestions().set(false));
        try (TestDedicatedServerContext server = context.worldBuilder().createServer(properties)) {
            registerCommands(server);
            try {
                ClientGameTestServers.connectToDedicatedServer(
                        context, server, "PlaySuggest Local Test");
                final Object commandRoot =
                        context.computeOnClient(
                                client -> client.getConnection().getCommands().getRoot());
                openCommand(context, "/play bri");
                final List<Suggestion> suggestions = awaitSuggestions(context, "duels_bridge_duel");
                final Suggestion bridge =
                        suggestions.stream()
                                .filter(s -> s.getText().equals("duels_bridge_duel"))
                                .findFirst()
                                .orElseThrow();
                check(
                        bridge.getTooltip() != null
                                && bridge.getTooltip().getString().equals("The Bridge Duel"),
                        "Bridge suggestion has its human-readable tooltip");
                check(
                        suggestions.stream().anyMatch(s -> s.getText().equals("bridge_server")),
                        "server's own /play suggestion is retained");
                context.getInput().pressKey(InputConstants.KEY_TAB);
                context.waitTicks(2);
                context.runOnClient(
                        client -> {
                            check(
                                    completion(client).isVisible(),
                                    "Tab displays the real chat suggestion list");
                            check(
                                    input(client).getValue().equals("/play bri"),
                                    "showing suggestions leaves typed command unchanged");
                            check(
                                    client.getConnection().getCommands().getRoot() == commandRoot,
                                    "server command tree root was not replaced");
                        });
                context.takeScreenshot("playsuggest-play-bri");
                context.getInput().pressKey(InputConstants.KEY_RETURN);
                context.waitFor(client -> RECEIVED.get() != null);
                check(
                        "play bri".equals(RECEIVED.get()),
                        "local server receives exactly play bri, got " + RECEIVED.get());

                openCommand(context, "/playsuggest_echo bri");
                final List<Suggestion> echo = awaitSuggestions(context, "bridge_server_echo");
                check(
                        echo.size() == 1,
                        "unrelated command retains only its server suggestion: " + echo);
                context.getInput().pressKey(InputConstants.KEY_RETURN);
                context.waitFor(client -> ECHO_RECEIVED.get() != null);
                check(
                        "playsuggest_echo bri".equals(ECHO_RECEIVED.get()),
                        "unrelated command is also sent unchanged");

                openCommand(context, "/play custom");
                final List<Suggestion> custom = awaitSuggestions(context, "custom_local");
                check(
                        custom.stream()
                                .anyMatch(
                                        s ->
                                                s.getText().equals("custom_local")
                                                        && s.getTooltip() != null
                                                        && s.getTooltip()
                                                                .getString()
                                                                .equals("Custom Local Queue")),
                        "entry added through the real configuration file is suggested");
                context.getInput().pressKey(InputConstants.KEY_ESCAPE);
                checkConfigCommand(context, config);
                LOGGER.info(
                        "PlaySuggest GameTest PASS: configured localhost; /play bri shows duels_bridge_duel (The Bridge Duel); server suggestion retained; command tree unchanged; server received '{}'; unrelated suggestions and command unchanged; config entry present",
                        RECEIVED.get());
            } finally {
                ClientGameTestServers.disconnectFromDedicatedServer(context);
            }
        } finally {
            try {
                if (before == null) {
                    Files.deleteIfExists(config);
                } else {
                    Files.write(config, before);
                }
            } catch (IOException exception) {
                throw new AssertionError("Cannot restore isolated test config", exception);
            }
        }
    }

    private static void checkConfigCommand(final ClientGameTestContext context, final Path config) {
        try {
            config(context, "queues set winter_party Winter Party", "winter_party (Winter Party)");
            openCommand(context, "/play winter");
            awaitSuggestions(context, "winter_party");
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            config(context, "queues set Winter Party", "A code uses only a-z, 0-9 and _.");
            config(context, "queues remove winter_party", "queues: custom_local");
            config(context, "servers add *.example.net", "servers: localhost, *.example.net");
            config(context, "servers remove *.example.net", "servers: localhost");
            config(context, "servers add example.net", "servers: localhost, example.net");
            config(context, "servers remove localhost", "servers: example.net");
            openCommand(context, "/play bri");
            final List<Suggestion> unlisted = awaitSuggestions(context, "bridge_server");
            check(
                    unlisted.size() == 1,
                    "a server that is not in the list keeps only its own suggestions: " + unlisted);
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            config(context, "servers add localhost", "localhost");
            config(context, "servers remove example.net", "servers: localhost");
            final String saved = Files.readString(config);
            check(
                    !saved.contains("winter_party"),
                    "a removed queue is still in the file: " + saved);
            check(!saved.contains("example"), "a removed server is still in the file: " + saved);

            final String broken = "{\"server\": []}";
            Files.writeString(config, broken);
            config(context, "reload", "could not be read or saved, so nothing changed");
            config(context, "servers add example.net", "could not be read or saved");
            config(context, "status", "queues: custom_local (Custom Local Queue)");
            check(Files.readString(config).equals(broken), "a broken file was overwritten");
        } catch (IOException exception) {
            throw new AssertionError(exception);
        }
    }

    private static void config(
            final ClientGameTestContext context, final String arguments, final String reply) {
        ClientGameTestCommands.clearChat(context);
        ClientGameTestCommands.runCommand(context, "playsuggest config " + arguments);
        ClientGameTestCommands.awaitChat(context, reply);
    }

    private static void registerCommands(final TestDedicatedServerContext server) {
        RECEIVED.set(null);
        ECHO_RECEIVED.set(null);
        server.runOnServer(
                minecraftServer -> {
                    final var dispatcher = minecraftServer.getCommands().getDispatcher();
                    dispatcher.register(
                            Commands.literal("play")
                                    .then(
                                            Commands.argument(
                                                            "code",
                                                            StringArgumentType.greedyString())
                                                    .suggests(
                                                            (command, builder) ->
                                                                    builder.suggest("bridge_server")
                                                                            .buildFuture())
                                                    .executes(
                                                            command -> {
                                                                RECEIVED.set(command.getInput());
                                                                return 1;
                                                            })));
                    dispatcher.register(
                            Commands.literal("playsuggest_echo")
                                    .then(
                                            Commands.argument(
                                                            "value",
                                                            StringArgumentType.greedyString())
                                                    .suggests(
                                                            (command, builder) ->
                                                                    builder.suggest(
                                                                                    "bridge_server_echo")
                                                                            .buildFuture())
                                                    .executes(
                                                            command -> {
                                                                ECHO_RECEIVED.set(
                                                                        command.getInput());
                                                                return 1;
                                                            })));
                });
    }

    private static void openCommand(final ClientGameTestContext context, final String command) {
        context.setScreen(() -> new ChatScreen("", false));
        context.getInput().typeChars(command);
    }

    private static List<Suggestion> awaitSuggestions(
            final ClientGameTestContext context, final String expected) {
        for (int tick = 0; tick < 200; tick++) {
            final List<Suggestion> result =
                    context.computeOnClient(
                            client -> {
                                final CompletableFuture<Suggestions> future =
                                        pending(completion(client));
                                if (future == null || !future.isDone()) {
                                    return List.of();
                                }
                                return future.join().getList();
                            });
            if (result.stream().anyMatch(s -> s.getText().equals(expected))) {
                return result;
            }
            context.waitTick();
        }
        throw new AssertionError("Chat did not suggest " + expected);
    }

    private static CommandSuggestions completion(final Minecraft client) {
        return field(
                (ChatScreen) client.gui.screen(), "commandSuggestions", CommandSuggestions.class);
    }

    private static EditBox input(final Minecraft client) {
        return field((ChatScreen) client.gui.screen(), "input", EditBox.class);
    }

    @SuppressWarnings("unchecked")
    private static CompletableFuture<Suggestions> pending(final CommandSuggestions suggestions) {
        return (CompletableFuture<Suggestions>)
                field(suggestions, "pendingSuggestions", CompletableFuture.class);
    }

    private static <T> T field(final Object object, final String name, final Class<T> type) {
        try {
            final Field field = object.getClass().getDeclaredField(name);
            field.setAccessible(true);
            return type.cast(field.get(object));
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError(
                    "Cannot inspect real chat completion field " + name, exception);
        }
    }

    private static void check(final boolean condition, final String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
