package io.github.brainage04.playsuggest.legacy.mixin;

import io.github.brainage04.playsuggest.PlayCode;
import io.github.brainage04.playsuggest.legacy.PlayCompletion;
import io.github.brainage04.playsuggest.legacy.PlaySuggestLegacy;
import java.util.List;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.IChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * 1.8.9 has no client command tree. TAB sends C14PacketTabComplete, the server answers
 * S3APacketTabComplete and {@code onAutocompleteResponse} (srg name func_146406_a) receives
 * the matches; Forge merges its own client-command completions in the same method, and this
 * mixin adds ours the same way. Nothing outside the response handling is touched, so
 * outgoing commands and the server's command handling are unchanged.
 *
 * <p>Selectors use MCP names. The build gives the Mixin annotation processor the MCP to srg
 * mapping it needs (Essential Loom does not pass one for 1.8.9), so it writes a refmap of the
 * production names; Loom remaps that refmap back to the development names for runClient.
 */
@Mixin(GuiChat.class)
public abstract class MixinGuiChat {
    private static final String SEPARATOR = ", ";

    @ModifyVariable(
            method = "onAutocompleteResponse",
            at = @At("HEAD"),
            argsOnly = true)
    private String[] playsuggest$merge(String[] server) {
        GuiTextField input = ((GuiChatAccessor) this).playsuggest$inputField();
        PlayCompletion.Result result = PlayCompletion.merge(
                server,
                input.getText(),
                input.getCursorPosition(),
                PlaySuggestLegacy.settings(),
                PlaySuggestLegacy.currentServerAddress());
        PlaySuggestLegacy.lastAdded(result.added());
        return result.entries();
    }

    /** 1.8.9 completion lists have no tooltips, so the list that vanilla prints names the codes. */
    @ModifyArg(
            method = "autocompletePlayerNames",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiNewChat;"
                            + "printChatMessageWithOptionalDeletion"
                            + "(Lnet/minecraft/util/IChatComponent;I)V"),
            index = 0)
    private IChatComponent playsuggest$nameCodes(IChatComponent list) {
        List<PlayCode> added = PlaySuggestLegacy.lastAdded();
        if (added.isEmpty()) return list;
        StringBuilder named = new StringBuilder();
        for (String entry : list.getUnformattedText().split(SEPARATOR)) {
            if (named.length() > 0) named.append(SEPARATOR);
            named.append(playsuggest$nameAndCode(entry, added));
        }
        return new ChatComponentText(named.toString());
    }

    private static String playsuggest$nameAndCode(String entry, List<PlayCode> added) {
        for (PlayCode code : added) {
            if (code.code().equals(entry)) return code.name() + " (" + entry + ")";
        }
        return entry;
    }
}
