package io.github.brainage04.playsuggest;

import com.google.gson.Gson;
import io.github.brainage04.minecraftmodconventions.ClientGameTestScenes;
import io.github.brainage04.minecraftmodconventions.GalleryKit;
import io.github.brainage04.minecraftmodconventions.GalleryView;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.numbers.BlankFormat;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.food.FoodConstants;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ScoreAccess;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;

/**
 * A copy of Hypixel's Bed Wars lobby of October 2026 on the local server. The texts and items are
 * those the real server sent. The map belongs to Hypixel and is not in this repo: the folder that
 * {@code GALLERY_LOBBY} names holds its {@code region} files and {@code lobby.json}.
 */
final class HypixelLobby {
    private static final int NETWORK_LEVEL = 98;

    private static final float NETWORK_LEVEL_PROGRESS = 0.069F;

    private static final List<String> SIDEBAR =
            List.of(
                    "§710/24/26  §8L18E",
                    "",
                    "Level: §723✫",
                    "",
                    "Progress: §b1.5k§7/§a5k",
                    " §8[§b■■■■§7■■■■■■§8]",
                    "",
                    "Tokens: §257,941",
                    "Slumber Tickets: §b99§7/99",
                    "",
                    "Total Kills: §a1,347",
                    "Total Wins: §a157",
                    "",
                    "§ewww.hypixel.net");

    private record Npc(List<Double> pos, float yaw, String texture, String signature) {}

    private record Hologram(List<Double> pos, String text) {}

    private record Contents(List<Npc> npcs, List<Hologram> holograms) {}

    /** Hypixel puts everyone here who enters the lobby. */
    static final GalleryView SPAWN = new GalleryView(-39.48D, 72.0D, -0.29D, -90.0F, 0.0F);

    private HypixelLobby() {}

    static Path folder() {
        final String folder = System.getenv("GALLERY_LOBBY");
        if (folder == null) {
            throw new IllegalStateException("GALLERY_LOBBY must name the folder of the lobby");
        }
        return Path.of(folder);
    }

    /** Needs the viewer in the lobby, because only a loaded chunk takes new entities. */
    static void furnish(final ServerPlayer viewer) {
        final MinecraftServer server = viewer.level().getServer();
        final Contents contents;
        try {
            contents =
                    new Gson()
                            .fromJson(
                                    Files.readString(folder().resolve("lobby.json")),
                                    Contents.class);
        } catch (final IOException failure) {
            throw new UncheckedIOException(failure);
        }
        for (final Npc npc : contents.npcs()) {
            summon(
                    server,
                    "mannequin",
                    npc.pos(),
                    ("{immovable:1b,hide_description:1b,NoGravity:1b,Rotation:[%sf,0f],"
                                    + "profile:{properties:[{name:\"textures\",value:\"%s\","
                                    + "signature:\"%s\"}]}}")
                            .formatted(npc.yaw(), npc.texture(), npc.signature()));
        }
        summon(server, "villager", List.of(-24.5D, 67.0D, 6.5D), "{NoAI:1b,Rotation:[135f,0f]}");
        for (final Hologram hologram : contents.holograms()) {
            summon(
                    server,
                    "armor_stand",
                    hologram.pos(),
                    "{Invisible:1b,NoGravity:1b,CustomNameVisible:1b,CustomName:\"%s\"}"
                            .formatted(hologram.text()));
        }
        showSidebar(server.getScoreboard());
        viewer.setGameMode(GameType.ADVENTURE);
    }

    static void showNews(final ServerPlayer viewer) {
        final ServerBossEvent news =
                new ServerBossEvent(
                        UUID.randomUUID(),
                        Component.literal("§e§lSKYBLOCK v0.27.2 - MINISTERS"),
                        BossEvent.BossBarColor.PINK,
                        BossEvent.BossBarOverlay.PROGRESS);
        news.addPlayer(viewer);
    }

    private static void summon(
            final MinecraftServer server,
            final String type,
            final List<Double> pos,
            final String data) {
        ClientGameTestScenes.runCommand(
                server,
                "summon minecraft:%s %s %s %s %s"
                        .formatted(type, pos.get(0), pos.get(1), pos.get(2), data));
    }

    private static void showSidebar(final Scoreboard scoreboard) {
        final Objective objective =
                scoreboard.addObjective(
                        "lobby",
                        ObjectiveCriteria.DUMMY,
                        Component.literal("§e§lBED WARS"),
                        ObjectiveCriteria.RenderType.INTEGER,
                        false,
                        BlankFormat.INSTANCE);
        for (int line = 0; line < SIDEBAR.size(); line++) {
            final ScoreAccess score =
                    scoreboard.getOrCreatePlayerScore(
                            ScoreHolder.forNameOnly("line" + line), objective);
            score.set(SIDEBAR.size() - line);
            score.display(Component.literal(SIDEBAR.get(line)));
        }
        scoreboard.setDisplayObjective(DisplaySlot.SIDEBAR, objective);
    }

    static GalleryKit kit(final ServerPlayer viewer) {
        final ItemStack profile = named(Items.PLAYER_HEAD, "§aMy Profile §7(Right Click)");
        profile.set(
                DataComponents.PROFILE, ResolvableProfile.createResolved(viewer.getGameProfile()));
        return GalleryKit.wearing(
                        ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY)
                .hotbar(
                        named(Items.COMPASS, "§aGame Menu §7(Right Click)"),
                        profile,
                        named(Items.EMERALD, "§aBed Wars Menu §7(Right Click)"),
                        ItemStack.EMPTY,
                        named(Items.CHEST, "§aCollectibles §7(Right Click)"),
                        ItemStack.EMPTY,
                        ItemStack.EMPTY,
                        named(Items.DYE.lime(), "§fPlayers: §aVisible §7(Right Click)"),
                        named(Items.NETHER_STAR, "§aLobby Selector §7(Right Click)"))
                .vitals(
                        viewer.getMaxHealth(),
                        FoodConstants.MAX_FOOD,
                        NETWORK_LEVEL,
                        NETWORK_LEVEL_PROGRESS,
                        0.0F);
    }

    private static ItemStack named(final ItemLike item, final String name) {
        final ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return stack;
    }
}
