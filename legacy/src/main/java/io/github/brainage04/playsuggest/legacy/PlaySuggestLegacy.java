package io.github.brainage04.playsuggest.legacy;

import io.github.brainage04.playsuggest.PlayCode;
import io.github.brainage04.playsuggest.PlaySuggestSettings;
import java.io.File;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;

@Mod(
        modid = "playsuggest",
        name = "PlaySuggest",
        useMetadata = true,
        clientSideOnly = true,
        acceptedMinecraftVersions = "[1.8.9]")
public final class PlaySuggestLegacy {
    private static volatile PlaySuggestSettings settings = PlaySuggestSettings.DEFAULTS;
    private static volatile List<PlayCode> lastAdded = Collections.emptyList();

    public static File configFile() {
        return new File(Minecraft.getMinecraft().mcDataDir, "config/playsuggest.json");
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

    public static String currentServerAddress() {
        ServerData data = Minecraft.getMinecraft().getCurrentServerData();
        return data == null ? null : data.serverIP;
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        reload();
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void onConnected(FMLNetworkEvent.ClientConnectedToServerEvent event) {
        reload();
    }

    private static void reload() {
        settings = PlaySuggestSettings.load(configFile().toPath(), settings);
    }
}
