package io.github.brainage04.playsuggest;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.StringArgumentType;
import io.github.brainage04.minecraftmodconventions.ClientGameTestCommands;
import io.github.brainage04.minecraftmodconventions.ClientGameTestMouse;
import io.github.brainage04.minecraftmodconventions.ClientGameTestPlayerActions;
import io.github.brainage04.minecraftmodconventions.ClientGameTestRecorder;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.minecraftmodconventions.ClientGameTestStages;
import io.github.brainage04.minecraftmodconventions.ClientGameTestWaits;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.Vec2;

/**
 * The film of PlaySuggest: a player queues for games from the chat, first without the mod's
 * suggestions and then with them. The local server stands in for Hypixel: it takes every {@code
 * /play} code and suggests none, as Hypixel does.
 */
@SuppressWarnings("UnstableApiUsage") // Fabric's GameTest API is marked unstable
public final class PlaySuggestShowcase {
    private static final String ELSEWHERE = "servers=\n";
    private static final String ALLOWED = "servers=localhost\n";
    private static final String OWN_QUEUE = ALLOWED + "play.winter_party=Winter Party\n";

    private static final int VIEW_CHUNKS = 12;
    private static final int LETTER_TICKS = 2;
    private static final int SETTLED_TICKS = 15;
    private static final int LOAD_TIMEOUT_TICKS = 2400;
    private static final int TIMEOUT_TICKS = 200;

    /** The list's place in the chat screen (CommandSuggestions.java in 26.3). */
    private static final int LIST_BOTTOM = 15;

    private static final int LIST_ROW = 12;
    private static final int MOST_ROWS = 10;

    private final ClientGameTestContext context;

    private PlaySuggestShowcase(final ClientGameTestContext context) {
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
                ClientGameTestServers.withDedicatedServer(
                        context,
                        properties,
                        "PlaySuggest showcase",
                        server -> prepare(context, server),
                        server -> new PlaySuggestShowcase(context).film());
            } finally {
                Files.write(config, before);
            }
        } catch (final IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private static void prepare(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        ClientGameTestStages.allowSettingForTake(
                context, "autoSuggestions", "The mod adds to the list the game opens as you type");
        context.runOnClient(client -> client.options.autoSuggestions().set(true));
        server.runOnServer(PlaySuggestShowcase::buildLobby);
    }

    private void film() {
        // The server sends chunks only as far as the client last asked for.
        ClientGameTestStages.allowSettingForTake(
                this.context, "renderDistance", "Load the whole scene before the film starts");
        this.context.runOnClient(
                client -> {
                    client.options.renderDistance().set(VIEW_CHUNKS);
                    client.options.broadcastOptions();
                });
        ClientGameTestWaits.waitForWholeView(this.context, SETTLED_TICKS, LOAD_TIMEOUT_TICKS);

        // The server's first command after a start takes longer than a tick.
        this.type("/play b");
        this.closeChat();
        this.context.waitTicks(SETTLED_TICKS);

        this.stage(
                "play.vanilla",
                "Queue for a game with /play",
                "Vanilla behavior (no codes are suggested)",
                () -> {
                    this.type("/play bed");
                    this.rest(30);
                });
        this.closeChat();

        this.configure(ALLOWED);
        this.stage(
                "play.codes",
                "Every /play code while you type",
                "Point at a code to read the game's name, and click it",
                () -> {
                    this.type("/play bedwars_e");
                    this.pointAt("/play bedwars_e", 0);
                    this.pointAt("/play bedwars_e", 1);
                    this.pointAt("/play bedwars_e", 2);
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
                    this.pointAt("/play blocking", 0);
                    this.press(InputConstants.KEY_TAB);
                    this.rest(10);
                    this.send("arcade_day_one");
                });

        this.configure(OWN_QUEUE);
        this.stage(
                "play.own",
                "Add queues of your own",
                "One line in config/playsuggest.properties",
                () -> {
                    this.type("/play winter");
                    this.pointAt("/play winter", 0);
                    this.press(InputConstants.KEY_TAB);
                    this.rest(10);
                    this.send("winter_party");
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

    /** The picture may stand still while the viewer reads it. */
    private void rest(final int ticks) {
        ClientGameTestStages.hold(this.context, ticks);
    }

    private void press(final int key) {
        this.context.getInput().holdKeyFor(key, ClientGameTestPlayerActions.VISIBLE_PRESS_TICKS);
        this.context.waitTicks(ClientGameTestPlayerActions.RELEASED_GAP_TICKS);
    }

    /** Opens the chat with the command key, which puts the slash there, and types the rest. */
    private void type(final String command) {
        this.rest(6);
        this.context.getInput().pressKey(options -> options.keyCommand);
        this.context.waitForScreen(ChatScreen.class);
        for (final char letter : command.substring(1).toCharArray()) {
            this.context.getInput().typeChar(letter);
            this.context.waitTicks(LETTER_TICKS);
        }
    }

    private void send(final String code) {
        this.press(InputConstants.KEY_RETURN);
        ClientGameTestCommands.awaitChat(this.context, "Sending you to " + code);
        this.rest(20);
    }

    private void closeChat() {
        this.press(InputConstants.KEY_ESCAPE);
        this.context.waitForScreen(null);
    }

    /** Rests the cursor behind a code in the open list, where its tooltip covers no code. */
    private void pointAt(final String typed, final int row) {
        final List<PlayCode> matches = PlayCatalogue.bundled().matching(typed, typed.length());
        final int rows = Math.clamp(matches.size(), 1, MOST_ROWS);
        final String code = matches.isEmpty() ? typed : matches.get(row).code();
        final Vec2 target =
                this.context.computeOnClient(
                        client ->
                                new Vec2(
                                        client.font.width("/play ") + client.font.width(code),
                                        client.getWindow().getGuiScaledHeight()
                                                - LIST_BOTTOM
                                                - (rows - row - 0.5F) * LIST_ROW));
        ClientGameTestMouse.glideTo(this.context, target);
        this.rest(16);
    }

    private void configure(final String text) {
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

    private static void buildLobby(final MinecraftServer server) {
        server.getCommands()
                .getDispatcher()
                .register(
                        Commands.literal("play")
                                .then(
                                        Commands.argument("code", StringArgumentType.greedyString())
                                                .executes(
                                                        command -> {
                                                            final String code =
                                                                    StringArgumentType.getString(
                                                                            command, "code");
                                                            command.getSource()
                                                                    .sendSystemMessage(
                                                                            Component.literal(
                                                                                            "Sending you to "
                                                                                                    + code
                                                                                                    + "...")
                                                                                    .withStyle(
                                                                                            ChatFormatting
                                                                                                    .GREEN));
                                                            return 1;
                                                        })));
        // A fill command fails where a chunk is not loaded yet.
        for (int x = -1; x <= 0; x++) {
            for (int z = -1; z <= 1; z++) {
                server.overworld().getChunk(x, z);
            }
        }
        server.setRespawnData(
                LevelData.RespawnData.of(Level.OVERWORLD, new BlockPos(0, -60, 0), 0.0F, 0.0F));
        for (final String command :
                List.of(
                        "gamerule respawn_radius 0",
                        // film-setting: the light stays the same through the film
                        "gamerule advance_time false",
                        // film-setting: no rain over the captions
                        "gamerule advance_weather false",
                        "gamerule spawn_mobs false",
                        // film-setting: set once, before the player joins
                        "time set noon",
                        "fill -12 -61 -6 12 -61 26 minecraft:deepslate_tiles",
                        "fill -2 -61 -6 2 -61 26 minecraft:polished_andesite",
                        "fill -9 -60 24 9 -54 24 minecraft:quartz_bricks",
                        "fill -2 -60 24 2 -56 24 minecraft:air",
                        "fill -9 -53 24 9 -53 24 minecraft:quartz_slab",
                        "fill -8 -59 23 -4 -56 23 minecraft:light_blue_stained_glass",
                        "fill 4 -59 23 8 -56 23 minecraft:lime_stained_glass",
                        "place feature minecraft:oak -8 -60 12",
                        "place feature minecraft:oak 8 -60 12",
                        "fill -3 -60 8 -3 -60 20 minecraft:oak_leaves[persistent=true]",
                        "fill 3 -60 8 3 -60 20 minecraft:oak_leaves[persistent=true]")) {
            server.getCommands()
                    .performPrefixedCommand(
                            server.createCommandSourceStack()
                                    .withPermission(PermissionSet.ALL_PERMISSIONS)
                                    .withSuppressedOutput(),
                            command);
        }
    }
}
