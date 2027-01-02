package io.github.brainage04.playsuggest.neoforge.checks;

import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import io.github.brainage04.playsuggest.PlaySuggest;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * This class lives in the {@code gametest} source set, which the conventions put on the mod's
 * development classpath, so NeoForge scans it as part of the mod and registers the subscriber. It
 * is never part of a release jar, and it does nothing unless the {@code playsuggest.clientChecks}
 * system property is set (only {@code :neoforge:runClientChecks} sets it).
 */
@EventBusSubscriber(modid = "playsuggest", value = Dist.CLIENT)
public final class ClientChecks {
    private static final int STATIC_LIMIT = 600;
    private static final int WORLD_LIMIT = 6000;
    private static final int STEP_LIMIT = 200;
    private static final String LOGIN_RELOAD_CODE = "bri_login_reload";

    private static int stage;
    private static int stageTicks;

    private ClientChecks() {}

    @EventBusSubscriber(modid = "playsuggest")
    public static final class ServerCommands {
        private ServerCommands() {}

        @SubscribeEvent
        public static void onRegisterCommands(final RegisterCommandsEvent event) {
            if (!Boolean.getBoolean("playsuggest.clientChecks")) {
                return;
            }
            event.getDispatcher()
                    .register(
                            Commands.literal("play")
                                    .then(
                                            Commands.argument("code", StringArgument.greedyString())
                                                    .suggests(
                                                            SuggestionProviders.serverOnly(
                                                                    (server, context, builder) ->
                                                                            builder.suggest(
                                                                                            "bridge_server")
                                                                                    .buildFuture()))));
        }
    }

    @SubscribeEvent
    public static void onTick(final ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("playsuggest.clientChecks")) {
            return;
        }
        ClientChecks.tick(event);
    }

    private static void tick(final ClientTickEvent.Post event) {
        final Minecraft client = Minecraft.getInstance();
        try {
            if (++stageTicks > limit()) {
                throw new AssertionError("timed out at stage " + stage);
            }
            switch (stage) {
                case 0 -> staticChecks(client);
                case 1 -> startWorld(client);
                case 2 -> openChat(client);
                case 3 -> assertMergedSuggestions(client);
                default -> throw new AssertionError("unexpected stage " + stage);
            }
        } catch (Throwable error) {
            fail(error);
        }
    }

    private static int limit() {
        if (stage == 0) {
            return STATIC_LIMIT;
        }
        if (stage == 1) {
            return WORLD_LIMIT;
        }
        return STEP_LIMIT;
    }

    private static void staticChecks(final Minecraft client) throws Exception {
        if (stageTicks < 40) {
            return;
        }
        final Path config = PlaySuggest.configPath();
        check(Files.exists(config), "configuration is not created at " + config);
        check(
                Files.readString(config).contains("\"hypixel.net\""),
                "default allowlist is missing from " + config);
        // Nothing else reloads the configuration between start-up and joining a world, so this
        // entry is suggested only if the LoggingIn listener reloads the file.
        Files.writeString(
                config, "{\"queues\": {\"" + LOGIN_RELOAD_CODE + "\": \"Bridge Login Reload\"}}\n");
        final boolean applied =
                Arrays.stream(CommandSuggestions.class.getDeclaredMethods())
                        .anyMatch(method -> method.getName().contains("playsuggest"));
        check(applied, "CommandSuggestionsMixin is not applied to CommandSuggestions");
        client.createWorldOpenFlows()
                .createFreshLevel(
                        "playsuggest-checks",
                        new LevelSettings(
                                "PlaySuggest checks",
                                GameType.CREATIVE,
                                LevelSettings.DifficultySettings.DEFAULT,
                                true,
                                WorldDataConfiguration.DEFAULT),
                        WorldOptions.defaultWithRandomSeed(),
                        WorldPresets::createNormalWorldDimensions,
                        null);
        advance();
    }

    private static void startWorld(final Minecraft client) throws Exception {
        if (client.getSingleplayerServer() == null
                || client.player == null
                || client.getConnection() == null
                || client.getSingleplayerServer().getPlayerList().getPlayers().isEmpty()) {
            return;
        }
        final ServerData data = client.getConnection().getServerData();
        if (data == null) {
            final Field field = ClientCommonPacketListenerImpl.class.getDeclaredField("serverData");
            field.setAccessible(true);
            field.set(
                    client.getConnection(),
                    new ServerData("Hypixel", "mc.hypixel.net", ServerData.Type.OTHER));
        } else {
            data.ip = "mc.hypixel.net";
        }
        client.setScreenAndShow(new ChatScreen("", false));
        advance();
    }

    private static void openChat(final Minecraft client) throws Exception {
        if (!(client.gui.screen() instanceof ChatScreen screen)) {
            return;
        }
        final EditBox input = field(screen, "input", EditBox.class);
        final CommandSuggestions suggestions =
                field(screen, "commandSuggestions", CommandSuggestions.class);
        // film-setting: this check runs on NeoForge, where nothing is filmed
        input.setValue("/play bri");
        suggestions.updateCommandInfo();
        advance();
    }

    @SuppressWarnings("unchecked")
    private static void assertMergedSuggestions(final Minecraft client) throws Exception {
        if (!(client.gui.screen() instanceof ChatScreen screen)) {
            return;
        }
        final CommandSuggestions suggestions =
                field(screen, "commandSuggestions", CommandSuggestions.class);
        final CompletableFuture<Suggestions> pending =
                field(suggestions, "pendingSuggestions", CompletableFuture.class);
        if (pending == null || !pending.isDone()) {
            return;
        }
        final List<Suggestion> merged = pending.join().getList();
        check(
                merged.stream()
                        .anyMatch(suggestion -> suggestion.getText().equals("duels_bridge_duel")),
                "the real completion path did not merge duels_bridge_duel: " + merged);
        check(
                merged.stream()
                        .anyMatch(suggestion -> suggestion.getText().equals("bridge_server")),
                "the server's own suggestion was not retained: " + merged);
        check(
                merged.stream()
                        .anyMatch(suggestion -> suggestion.getText().equals(LOGIN_RELOAD_CODE)),
                "the configuration was not reloaded when the player logged in: " + merged);
        final Suggestion bridge =
                merged.stream()
                        .filter(suggestion -> suggestion.getText().equals("duels_bridge_duel"))
                        .findFirst()
                        .orElseThrow();
        check(
                bridge.getTooltip() != null
                        && bridge.getTooltip().getString().equals("The Bridge Duel"),
                "duels_bridge_duel lacks its bundled name as tooltip: " + bridge.getTooltip());
        pass(
                "mixin applied and merged duels_bridge_duel through CommandSuggestions; configuration at "
                        + PlaySuggest.configPath()
                        + " reloaded at login");
        client.stop();
    }

    @SuppressWarnings("unchecked")
    private static <T> T field(final Object target, final String name, final Class<T> type)
            throws Exception {
        final Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return (T) field.get(target);
    }

    private static void advance() {
        stage++;
        stageTicks = 0;
    }

    private static void pass(final String message) {
        write("PASS " + message);
    }

    private static void fail(final Throwable error) {
        write("FAIL " + error);
        Minecraft.getInstance().stop();
    }

    private static void write(final String line) {
        final File file = new File(Minecraft.getInstance().gameDirectory, "result.txt");
        try {
            Files.writeString(file.toPath(), line + "\n");
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot write " + file, exception);
        }
    }

    private static void check(final boolean condition, final String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
