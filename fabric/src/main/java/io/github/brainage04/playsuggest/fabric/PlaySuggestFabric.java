package io.github.brainage04.playsuggest.fabric;

import io.github.brainage04.playsuggest.ConfigCommand;
import io.github.brainage04.playsuggest.PlaySuggest;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;

public final class PlaySuggestFabric implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        PlaySuggest.initialize(FabricLoader.getInstance().getConfigDir());
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> PlaySuggest.reload());
        ClientCommandRegistrationCallback.EVENT.register(
                (dispatcher, registryAccess) -> dispatcher.register(ConfigCommand.create()));
    }
}
