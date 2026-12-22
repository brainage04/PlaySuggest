package io.github.brainage04.playsuggest.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.brigadier.suggestion.Suggestions;
import io.github.brainage04.playsuggest.PlaySuggest;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(CommandSuggestions.class)
abstract class CommandSuggestionsMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow @Final private EditBox input;
    @Shadow @Final private Screen screen;

    @ModifyExpressionValue(
            method = "updateCommandInfo",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lcom/mojang/brigadier/CommandDispatcher;getCompletionSuggestions(Lcom/mojang/brigadier/ParseResults;I)Ljava/util/concurrent/CompletableFuture;"))
    private CompletableFuture<Suggestions> updateCommandInfo$add(
            final CompletableFuture<Suggestions> original) {
        // Do not affect command blocks, the server's command tree or outgoing chat/command packets.
        if (!(this.screen instanceof ChatScreen)) {
            return original;
        }
        return PlaySuggest.addTo(
                original, this.minecraft, this.input.getValue(), this.input.getCursorPosition());
    }
}
