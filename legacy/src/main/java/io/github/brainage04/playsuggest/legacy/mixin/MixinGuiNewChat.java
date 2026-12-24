package io.github.brainage04.playsuggest.legacy.mixin;

import io.github.brainage04.playsuggest.PlayCode;
import io.github.brainage04.playsuggest.legacy.PlaySuggestLegacy;
import java.util.List;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.IChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * 1.8.9 completion lists have no tooltips, so the candidate list line that vanilla prints to
 * chat names the added codes.
 */
@Mixin(GuiNewChat.class)
public abstract class MixinGuiNewChat {
    /** GuiChat.autocompletePlayerNames prints its list, and only that, under this id. */
    private static final int COMPLETION_LIST_ID = 1;

    private static final String SEPARATOR = ", ";

    @ModifyVariable(method = "printChatMessageWithOptionalDeletion", at = @At("HEAD"), argsOnly = true)
    private IChatComponent playsuggest$nameCodes(IChatComponent message, IChatComponent original, int id) {
        List<PlayCode> added = PlaySuggestLegacy.lastAdded();
        if (id != COMPLETION_LIST_ID || added.isEmpty()) return message;
        String line = message.getUnformattedText();
        StringBuilder named = new StringBuilder();
        for (String entry : line.split(SEPARATOR)) {
            if (named.length() > 0) named.append(SEPARATOR);
            named.append(nameAndCode(entry, added));
        }
        return new ChatComponentText(named.toString());
    }

    private static String nameAndCode(String entry, List<PlayCode> added) {
        for (PlayCode code : added) {
            if (code.code().equals(entry)) return code.name() + " (" + entry + ")";
        }
        return entry;
    }
}
