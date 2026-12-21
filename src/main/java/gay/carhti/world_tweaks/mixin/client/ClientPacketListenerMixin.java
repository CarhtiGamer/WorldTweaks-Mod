package gay.carhti.world_tweaks.mixin.client;

import gay.carhti.world_tweaks.tweaks.survival.AutoFishingTweak;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
    @Inject(method = "handleSoundEvent", at = @At("TAIL"))
    private void worldTweaks$onSoundEvent(ClientboundSoundPacket packet, CallbackInfo ci) {
        AutoFishingTweak.onSoundPacket(packet);
    }
}