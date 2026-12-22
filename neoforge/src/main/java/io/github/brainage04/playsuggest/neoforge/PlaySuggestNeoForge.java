package io.github.brainage04.playsuggest.neoforge;

import io.github.brainage04.playsuggest.ConfigCommand;
import io.github.brainage04.playsuggest.PlaySuggest;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = PlaySuggest.MOD_ID, dist = Dist.CLIENT)
public final class PlaySuggestNeoForge {
    public PlaySuggestNeoForge() {
        PlaySuggest.initialize(FMLPaths.CONFIGDIR.get());
        NeoForge.EVENT_BUS.addListener(
                ClientPlayerNetworkEvent.LoggingIn.class, event -> PlaySuggest.reload());
        NeoForge.EVENT_BUS.addListener(
                RegisterClientCommandsEvent.class,
                event -> event.getDispatcher().register(ConfigCommand.create()));
    }
}
