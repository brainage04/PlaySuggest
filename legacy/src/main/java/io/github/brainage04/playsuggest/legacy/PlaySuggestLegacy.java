package io.github.brainage04.playsuggest.legacy;

import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(
        modid = "playsuggest",
        name = "PlaySuggest",
        useMetadata = true,
        clientSideOnly = true,
        acceptedMinecraftVersions = "[1.8.9]")
public final class PlaySuggestLegacy {
    public static final Logger LOGGER = LogManager.getLogger("playsuggest");
    private static PlayCatalogue bundled;
    private static volatile PlaySuggestSettings settings;
    private static volatile List<PlayCode> lastAdded = Collections.emptyList();

    public static File configFile() {
        return new File(Minecraft.getMinecraft().mcDataDir, "config/playsuggest.properties");
    }

    public static PlaySuggestSettings settings() {
        return settings;
    }

    public static List<PlayCode> lastAdded() {
        return lastAdded;
    }

    public static void lastAdded(List<PlayCode> added) {
        lastAdded = added;
    }

    public static GuiTextField chatInputField() {
        Object screen = Minecraft.getMinecraft().currentScreen;
        if (screen == null) throw new IllegalStateException("No chat screen is open");
        try {
            return (GuiTextField) ChatInputFields.of(screen.getClass()).get(screen);
        } catch (IllegalAccessException exception) {
            throw new IllegalStateException("Cannot read the chat input", exception);
        }
    }

    public static String currentServerAddress() {
        ServerData data = Minecraft.getMinecraft().getCurrentServerData();
        return data == null ? null : data.serverIP;
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        try {
            bundled = PlayCatalogue.bundled();
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot load PlaySuggest's bundled catalogue", exception);
        }
        reload();
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void onConnected(FMLNetworkEvent.ClientConnectedToServerEvent event) {
        reload();
    }

    public static synchronized void reload() {
        PlayCatalogue catalogue = bundled;
        if (catalogue == null) return;
        try {
            settings = PlaySuggestSettings.load(configFile(), catalogue);
        } catch (IOException | IllegalArgumentException exception) {
            LOGGER.error(
                    "Cannot read {}; using bundled defaults until reconnect", configFile(), exception);
            settings = PlaySuggestSettings.defaults(catalogue);
        }
    }
}
