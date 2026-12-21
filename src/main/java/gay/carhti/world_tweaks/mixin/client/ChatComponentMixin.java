package gay.carhti.world_tweaks.mixin.client;

import gay.carhti.world_tweaks.tweaks.visual.LongerChatHistoryTweak;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {
    @ModifyConstant(
            method = {"addMessageToDisplayQueue", "addMessageToQueue", "addMessage", "addRecentChat"},
            constant = @Constant(intValue = 100),
            require = 0
    )
    private int worldTweaks$modifyMaxChatHistory(int originalMax) {
        return LongerChatHistoryTweak.getMaxChatLines(originalMax);
    }

    @Inject(method = "clearMessages", at = @At("HEAD"), cancellable = true)
    private void worldTweaks$keepPersistentChatOnLeave(boolean clearSentMsgHistory, CallbackInfo ci) {
        if (LongerChatHistoryTweak.isPersistentHistoryEnabled()) {
            LongerChatHistoryTweak.saveToDisk();
            ci.cancel();
        }
    }

    @Inject(method = "addMessageToQueue", at = @At("HEAD"))
    private void worldTweaks$recordPersistedMessage(GuiMessage message, CallbackInfo ci) {
        LongerChatHistoryTweak.onMessageAdded(message);
    }
}