package io.github.brainage04.playsuggest.legacy.mixin;

import io.github.brainage04.playsuggest.legacy.PlayCode;
import io.github.brainage04.playsuggest.legacy.PlaySuggestLegacy;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.IChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 1.8.9 completion lists have no tooltips, so the candidate list line that vanilla prints to
 * chat carries the names instead. The line is printed from the same response handler that
 * merged the codes, so the annotation is appended to that first message only.
 */
@Mixin(GuiNewChat.class)
public abstract class MixinGuiNewChat {
    @Inject(method = "printChatMessageWithOptionalDeletion", at = @At("HEAD"))
    private void playsuggest$annotate(IChatComponent message, int id, CallbackInfo callback) {
        List<PlayCode> added = PlaySuggestLegacy.lastAdded();
        if (added.isEmpty()) return;
        PlaySuggestLegacy.lastAdded(Collections.emptyList());
        if (!message.getUnformattedText().contains(added.get(0).code())) return;
        StringBuilder names = new StringBuilder();
        for (PlayCode code : added) {
            if (names.length() > 0) names.append(", ");
            names.append(code.code()).append(" (").append(code.name()).append(')');
        }
        message.appendSibling(new ChatComponentText(", " + names));
    }
}
