package io.github.brainage04.playsuggest;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.brainage04.minecraftmodconventions.ClientGameTestCommands;
import io.github.brainage04.minecraftmodconventions.GalleryKit;
import io.github.brainage04.minecraftmodconventions.GalleryView;
import io.github.brainage04.minecraftmodconventions.NaturalGallery;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Takes the three store pictures of PlaySuggest, each in another place. */
@SuppressWarnings("UnstableApiUsage") // Fabric marks its client GameTest API experimental
public final class PlaySuggestGallery implements FabricClientGameTest {
    // The places are picked for the clearing-frozen-peak-ring world in gallery-worlds.json.
    private static final GalleryView PLAINS = new GalleryView(104.5D, 93.0D, 0.5D, -16.0F, 12.0F);
    private static final GalleryView MEADOW =
            new GalleryView(-1903.5D, 94.0D, 1704.5D, 96.4F, 12.0F);
    private static final GalleryView HILLTOP =
            new GalleryView(-10.5D, 120.0D, -290.5D, 131.6F, 12.0F);

    @Override
    public void runTest(final ClientGameTestContext context) {
        // film-setting: nothing may attack the viewer while the chat is open
        NaturalGallery.run(
                context,
                Difficulty.PEACEFUL,
                level -> {
                    PlaySuggestShowcase.registerPlay(level.getServer());
                    return PLAINS;
                },
                PlaySuggestGallery::takePictures);
    }

    private static void takePictures(final NaturalGallery gallery) {
        final ClientGameTestContext context = gallery.context();
        final PlaySuggestShowcase chat = new PlaySuggestShowcase(context);
        chat.configure(PlaySuggestShowcase.ALLOWED);
        // The mod adds to the list that the game opens while a player types.
        context.runOnClient(client -> client.options.autoSuggestions().set(true));
        if (gallery.wants("01-every-play-code")) {
            gallery.arrive(PLAINS, kit(), _ -> {});
            chat.type("/play bedwars_e");
            chat.pointAtMatch("/play bedwars_e", 1);
            gallery.capture("01-every-play-code");
            chat.closeChat();
        }
        if (gallery.wants("02-search-by-name")) {
            gallery.arrive(MEADOW, kit(), _ -> {});
            chat.type("/play blocking");
            chat.pointAtMatch("/play blocking", 0);
            gallery.capture("02-search-by-name");
            chat.closeChat();
        }
        if (gallery.wants("03-your-own-queues")) {
            gallery.arrive(HILLTOP, kit(), _ -> {});
            chat.type("/playsuggest config queues set winter_party Winter Party");
            chat.press(InputConstants.KEY_RETURN);
            ClientGameTestCommands.awaitChat(context, "Winter Party (winter_party)");
            chat.type("/play winter");
            chat.pointAt("winter_party", 0, 1);
            gallery.capture("03-your-own-queues");
            chat.closeChat();
        }
    }

    private static GalleryKit kit() {
        return GalleryKit.wearing(
                        Items.IRON_HELMET,
                        Items.DIAMOND_CHESTPLATE,
                        Items.IRON_LEGGINGS,
                        Items.DIAMOND_BOOTS)
                .hotbar(
                        new ItemStack(Items.DIAMOND_SWORD),
                        new ItemStack(Items.IRON_AXE),
                        new ItemStack(Items.IRON_SHOVEL),
                        new ItemStack(Items.DIAMOND_PICKAXE),
                        new ItemStack(Items.BREAD, 23),
                        new ItemStack(Items.GOLDEN_APPLE, 3),
                        new ItemStack(Items.LAVA_BUCKET),
                        new ItemStack(Items.COBBLESTONE, 52),
                        new ItemStack(Items.WATER_BUCKET))
                .vitals(18.0F, 17, 14, 0.4F, 0.0F);
    }
}
