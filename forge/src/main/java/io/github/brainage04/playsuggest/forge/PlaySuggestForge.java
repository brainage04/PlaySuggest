package io.github.brainage04.playsuggest.forge;

import io.github.brainage04.playsuggest.ConfigCommand;
import io.github.brainage04.playsuggest.PlaySuggest;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;

@Mod(PlaySuggest.MOD_ID)
public final class PlaySuggestForge {
    public PlaySuggestForge() {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            PlaySuggest.initialize(FMLPaths.CONFIGDIR.get());
            ClientPlayerNetworkEvent.LoggingIn.BUS.addListener(event -> PlaySuggest.reload());
            RegisterClientCommandsEvent.BUS.addListener(
                    event -> event.getDispatcher().register(ConfigCommand.create()));
        }
    }
}
