package io.github.brainage04.playsuggest;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import io.github.brainage04.minecraftmodconventions.ClientGameTestCommands;
import io.github.brainage04.minecraftmodconventions.ClientGameTestMouse;
import io.github.brainage04.minecraftmodconventions.ClientGameTestPlayerActions;
import io.github.brainage04.minecraftmodconventions.ClientGameTestRecorder;
import io.github.brainage04.minecraftmodconventions.ClientGameTestScenes;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.minecraftmodconventions.ClientGameTestStages;
import io.github.brainage04.minecraftmodconventions.ClientGameTestTyping;
import io.github.brainage04.minecraftmodconventions.ClientGameTestWaits;
import io.github.brainage04.minecraftmodconventions.RecordingPerformance;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.Vec2;
import org.apache.commons.io.FileUtils;

/**
 * The film of PlaySuggest: a player queues for games from the chat, first without the mod's
 * suggestions and then with them. The local server stands in for Hypixel: it takes every {@code
 * /play} code, and suggests a code of its own in one scene.
 */
@SuppressWarnings("UnstableApiUsage") // Fabric's GameTest API is marked unstable
public final class PlaySuggestShowcase {
    private static final String ELSEWHERE = "{\"servers\": []}";
    static final String ALLOWED = "{\"servers\": [\"localhost\"]}";

    private static final String SERVER_CODE = "bedwars_christmas";

    private static final int VIEW_CHUNKS = 16;
    private static final int SETTLED_TICKS = 15;
    private static final int LOAD_TIMEOUT_TICKS = 2400;

    /** The skins of the lobby's NPCs are downloaded when they come into view. */
    private static final int SKIN_TICKS = 600;

    /**
     * The list ends 12 + 3 pixels above the screen's lower edge (26.3 CommandSuggestions.java:167,
     * 486-489) and holds 10 rows (ChatScreen.java:69). The screen keeps both in private fields.
     */
    private static final int LIST_BOTTOM = 15;

    private static final int MOST_ROWS = 10;

    private static volatile boolean serverSuggests;
    private static volatile String queued = "";
    private static boolean playRegistered;

    private final ClientGameTestContext context;

    PlaySuggestShowcase(final ClientGameTestContext context) {
        this.context = context;
    }

    public static void film(final ClientGameTestContext context) {
        final Path config = PlaySuggest.configPath();
        final Properties properties = ClientGameTestServers.flatServerProperties();
        properties.setProperty("view-distance", Integer.toString(VIEW_CHUNKS));
        try {
            final byte[] before = Files.readAllBytes(config);
            try {
                Files.writeString(config, ELSEWHERE);
                registerPlay();
                filmInLobby(context, properties);
            } finally {
                Files.write(config, before);
            }
        } catch (final IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private static void filmInLobby(
            final ClientGameTestContext context, final Properties properties) {
        ClientGameTestRecorder.startRecording(context);
        try (TestDedicatedServerContext server =
                context.worldBuilder()
                        .adjustSettings(creator -> copyLobby())
                        .createServer(properties)) {
            server.runOnServer(RecordingPerformance::trackServer);
            server.runOnServer(PlaySuggestShowcase::prepare);
            ClientGameTestStages.allowSettingForTake(
                    context,
                    "autoSuggestions",
                    "The mod adds to the list the game opens as you type");
            context.runOnClient(client -> client.options.autoSuggestions().set(true));
            try {
                ClientGameTestServers.connectToDedicatedServer(
                        context, server, "PlaySuggest showcase");
                new PlaySuggestShowcase(context).film(server);
            } finally {
                ClientGameTestServers.disconnectFromDedicatedServer(context);
            }
        } finally {
            RecordingPerformance.untrackServer();
            ClientGameTestRecorder.stopRecording(context);
        }
    }

    /** The test framework has just deleted the old world, and starts the server after this. */
    private static void copyLobby() {
        final Path world = Path.of("world", "dimensions", "minecraft", "overworld");
        try {
            for (final String kind : List.of("region", "entities", "poi")) {
                FileUtils.copyDirectory(
                        HypixelLobby.folder().resolve(kind).toFile(), world.resolve(kind).toFile());
            }
        } catch (final IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private void film(final TestDedicatedServerContext server) {
        // The server sends chunks only as far as the client last asked for.
        ClientGameTestStages.allowSettingForTake(
                this.context, "renderDistance", "Load the whole scene before the film starts");
        this.context.runOnClient(
                client -> {
                    client.options.renderDistance().set(VIEW_CHUNKS);
                    client.options.broadcastOptions();
                });
        server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer viewer =
                            minecraftServer.getPlayerList().getPlayers().getFirst();
                    HypixelLobby.SPAWN.place(viewer);
                    HypixelLobby.furnish(viewer);
                    HypixelLobby.kit(viewer).equip(viewer);
                });
        ClientGameTestWaits.waitForWholeView(this.context, SETTLED_TICKS, LOAD_TIMEOUT_TICKS);
        this.context.waitTicks(SKIN_TICKS);
        ClientGameTestCommands.clearChat(this.context);

        // The first completion of a session took 114 ms on the server, so it happens off camera.
        this.type("/play b");
        this.closeChat();
        this.context.waitTicks(SETTLED_TICKS);

        this.stage(
                "play.vanilla",
                "Queue for a game with /play",
                "Vanilla behavior (no codes are suggested)",
                () -> {
                    this.type("/play bed");
                });
        this.closeChat();

        this.configure(ALLOWED);
        this.stage(
                "play.codes",
                "Every /play code while you type",
                "Point at a code to read the game's name, and click it",
                () -> {
                    this.type("/play bedwars_e");
                    this.pointAtMatch("/play bedwars_e", 0);
                    this.pointAtMatch("/play bedwars_e", 1);
                    this.pointAtMatch("/play bedwars_e", 2);
                    this.allowCompletion("bedwars_eight_one_rush");
                    ClientGameTestPlayerActions.clickMouse(
                            this.context, InputConstants.MOUSE_BUTTON_LEFT);
                    this.send("bedwars_eight_");
                });

        this.stage(
                "play.names",
                "Search by the name in the game menu",
                "Tab fills in the code",
                () -> {
                    this.type("/play blocking");
                    this.pointAtMatch("/play blocking", 0);
                    this.allowCompletion("arcade_day_one");
                    this.press(InputConstants.KEY_TAB);
                    this.rest(10);
                    this.send("arcade_day_one");
                });

        serverSuggests = true;
        this.stage(
                "play.server",
                "The server's own suggestions stay",
                "In the same list, with their tooltips",
                () -> {
                    this.type("/play bedwars_c");
                    this.pointAt(SERVER_CODE, 2, 3);
                    this.rest(10);
                    this.allowCompletion(SERVER_CODE);
                    this.press(InputConstants.KEY_TAB);
                    this.rest(10);
                    this.send(SERVER_CODE);
                });
        serverSuggests = false;

        this.stage(
                "play.unknown",
                "A queue PlaySuggest does not know",
                "winter_party is not in the list",
                () -> {
                    this.type("/play winter");
                });
        this.closeChat();

        this.stage(
                "play.own",
                "Add queues of your own",
                "/playsuggest config queues set <code> <name>",
                () -> {
                    this.type("/playsuggest config queues set winter_party Winter Party");
                    this.press(InputConstants.KEY_RETURN);
                    this.awaitAnswer("Winter Party (winter_party)");
                    this.type("/play winter");
                    this.pointAt("winter_party", 0, 1);
                    this.rest(10);
                    this.allowCompletion("winter_party");
                    this.press(InputConstants.KEY_TAB);
                    this.rest(10);
                    this.send("winter_party");
                });
        this.stage(
                "play.rename",
                "Or give a queue your own name",
                "The same command renames bedwars_castle",
                () -> {
                    this.type("/playsuggest config queues set bedwars_castle Castle Night");
                    this.press(InputConstants.KEY_RETURN);
                    this.awaitAnswer("Castle Night (bedwars_castle)");
                    this.type("/play bedwars_cas");
                    this.pointAt("bedwars_castle", 0, 1);
                });
        this.closeChat();
        this.stage(
                "play.servers",
                "Pick the servers it works on",
                "/playsuggest config servers add <host>",
                () -> {
                    this.type("/playsuggest config servers add play.example.net");
                    this.press(InputConstants.KEY_RETURN);
                    this.awaitAnswer("localhost, play.example.net");
                });
    }

    private void stage(
            final String id, final String title, final String subtitle, final Runnable action) {
        ClientGameTestCommands.clearChat(this.context);
        ClientGameTestStages.markStage(id);
        ClientGameTestRecorder.showStep(this.context, id, title, subtitle);
        action.run();
        ClientGameTestStages.endStage(this.context, id);
    }

    private void rest(final int ticks) {
        ClientGameTestStages.hold(this.context, ticks);
    }

    private void allowCompletion(final String code) {
        ClientGameTestStages.allowInstantText(
                this.context, "/play " + code, "The player takes a suggestion from the list");
    }

    private void awaitAnswer(final String text) {
        ClientGameTestStages.hold(() -> ClientGameTestCommands.awaitChat(this.context, text));
    }

    void press(final int key) {
        ClientGameTestStages.hold(
                () -> {
                    this.context
                            .getInput()
                            .holdKeyFor(key, ClientGameTestPlayerActions.VISIBLE_PRESS_TICKS);
                    this.context.waitTicks(ClientGameTestPlayerActions.RELEASED_GAP_TICKS);
                });
    }

    /** Opens the chat with the command key, which puts the slash there, and types the rest. */
    void type(final String command) {
        this.rest(6);
        this.context.getInput().pressKey(options -> options.keyCommand);
        this.context.waitForScreen(ChatScreen.class);
        // One letter changes too few pixels for the check on frozen pictures.
        ClientGameTestStages.hold(
                () -> ClientGameTestTyping.type(this.context, command.substring(1)));
    }

    private void send(final String code) {
        this.press(InputConstants.KEY_RETURN);
        ClientGameTestCommands.awaitChat(this.context, "Sending you to ");
        if (!queued.startsWith(code)) {
            throw new AssertionError("Expected the queue " + code + ", got " + queued);
        }
    }

    void closeChat() {
        this.press(InputConstants.KEY_ESCAPE);
        // With the list open, the first press closes only the list.
        if (this.context.computeOnClient(client -> client.gui.screen() != null)) {
            this.press(InputConstants.KEY_ESCAPE);
        }
        this.context.waitForScreen(null);
    }

    void pointAtMatch(final String typed, final int row) {
        final List<PlayCode> matches = PlayCatalogue.bundled().matching(typed, typed.length());
        this.pointAt(matches.get(row).code(), row, Math.min(matches.size(), MOST_ROWS));
        this.rest(10);
    }

    /** Rests the cursor behind a code in the open list, where its tooltip covers no code. */
    void pointAt(final String code, final int row, final int rows) {
        final Vec2 target =
                this.context.computeOnClient(
                        client ->
                                new Vec2(
                                        client.font.width("/play ") + client.font.width(code),
                                        client.getWindow().getGuiScaledHeight()
                                                - LIST_BOTTOM
                                                - (rows - row - 0.5F)
                                                        * CommandSuggestions.LINE_HEIGHT));
        ClientGameTestMouse.glideTo(this.context, target);
        this.rest(6);
    }

    void configure(final String text) {
        this.context.runOnClient(
                client -> {
                    try {
                        Files.writeString(PlaySuggest.configPath(), text);
                    } catch (final IOException failure) {
                        throw new UncheckedIOException(failure);
                    }
                    PlaySuggest.reload();
                });
    }

    private static CompletableFuture<Suggestions> suggest(
            final MinecraftServer server,
            final CommandContext<? extends SuggestionContext> command,
            final SuggestionsBuilder builder) {
        if (serverSuggests && SERVER_CODE.startsWith(builder.getRemaining())) {
            builder.suggest(SERVER_CODE, Component.literal("From the server: Christmas Bed Wars"));
        }
        return builder.buildFuture();
    }

    static void registerPlay() {
        if (playRegistered) {
            return;
        }
        playRegistered = true;
        CommandRegistrationCallback.EVENT.register(
                (dispatcher, registryAccess, environment) ->
                        dispatcher.register(
                                Commands.literal("play")
                                        .then(
                                                Commands.argument(
                                                                "code",
                                                                StringArgument.greedyString())
                                                        .suggests(
                                                                SuggestionProviders.serverOnly(
                                                                        PlaySuggestShowcase
                                                                                ::suggest))
                                                        .executes(
                                                                command -> {
                                                                    queued =
                                                                            StringArgument
                                                                                    .getString(
                                                                                            command,
                                                                                            "code");
                                                                    command.getSource()
                                                                            .sendSystemMessage(
                                                                                    Component
                                                                                            .literal(
                                                                                                    "Sending you to mini7A!")
                                                                                            .withStyle(
                                                                                                    ChatFormatting
                                                                                                            .GREEN));
                                                                    return 1;
                                                                }))));
    }

    private static void prepare(final MinecraftServer server) {
        server.setRespawnData(
                LevelData.RespawnData.of(
                        Level.OVERWORLD,
                        BlockPos.containing(HypixelLobby.SPAWN.position()),
                        HypixelLobby.SPAWN.yaw(),
                        HypixelLobby.SPAWN.pitch()));
        for (final String command :
                List.of(
                        "gamerule respawn_radius 0",
                        // film-setting: the light stays the same through the film
                        "gamerule advance_time false",
                        // film-setting: no rain over the captions
                        "gamerule advance_weather false",
                        "gamerule spawn_mobs false",
                        // film-setting: set once, before the player joins
                        "time set noon")) {
            ClientGameTestScenes.runCommand(server, command);
        }
    }
}
