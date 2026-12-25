package io.github.brainage04.playsuggest;

import io.github.brainage04.minecraftmodconventions.ClientGameTestCommands;
import io.github.brainage04.minecraftmodconventions.GalleryView;
import io.github.brainage04.minecraftmodconventions.NaturalGallery;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.world.Difficulty;

/** Takes the two store pictures of PlaySuggest, both in {@link HypixelLobby}. */
@SuppressWarnings("UnstableApiUsage") // Fabric marks its client GameTest API experimental
public final class PlaySuggestGallery implements FabricClientGameTest {
    /** Hypixel puts everyone here who enters the lobby. */
    private static final GalleryView SPAWN = new GalleryView(-39.48D, 72.0D, -0.29D, -90.0F, 0.0F);

    private static final GalleryView PLAZA = new GalleryView(-19.5D, 67.0D, 3.5D, -108.0F, -6.0F);

    /** Fewer chunks than the lobby has, whose empty chunks may not count. */
    private static final int LOBBY_RADIUS_CHUNKS = 7;

    /** The skins of the lobby's NPCs are downloaded when they come into view. */
    private static final int SKIN_TICKS = 200;

    @Override
    public void runTest(final ClientGameTestContext context) {
        // NaturalGallery copies these chunks into its world.
        System.setProperty("gallery.region", HypixelLobby.folder().resolve("region").toString());
        System.setProperty("gallery.radius", Integer.toString(LOBBY_RADIUS_CHUNKS));
        // film-setting: nothing may attack the viewer while the chat is open
        NaturalGallery.run(
                context,
                Difficulty.PEACEFUL,
                level -> {
                    PlaySuggestShowcase.registerPlay(level.getServer());
                    return SPAWN;
                },
                PlaySuggestGallery::takePictures);
    }

    private static void takePictures(final NaturalGallery gallery) {
        final ClientGameTestContext context = gallery.context();
        final PlaySuggestShowcase chat = new PlaySuggestShowcase(context);
        chat.configure(PlaySuggestShowcase.ALLOWED);
        // film-setting: the mod adds to the list that the game opens while a player types
        context.runOnClient(client -> client.options.autoSuggestions().set(true));
        gallery.settle();
        gallery.onServer(HypixelLobby::furnish);
        if (gallery.wants("01-every-play-code")) {
            stand(gallery, SPAWN);
            chat.type("/play bedwars_e");
            chat.pointAtMatch("/play bedwars_e", 1);
            gallery.capture("01-every-play-code");
            chat.closeChat();
        }
        if (gallery.wants("02-search-by-name")) {
            stand(gallery, PLAZA);
            chat.type("/play doubles");
            chat.pointAtMatch("/play doubles", 4);
            gallery.capture("02-search-by-name");
            chat.closeChat();
        }
    }

    private static void stand(final NaturalGallery gallery, final GalleryView view) {
        gallery.onServer(
                viewer -> {
                    HypixelLobby.kit(viewer).equip(viewer);
                    view.place(viewer);
                });
        gallery.look(view, CameraType.FIRST_PERSON);
        gallery.settle();
        gallery.context().waitTicks(SKIN_TICKS);
        ClientGameTestCommands.clearChat(gallery.context());
    }
}
