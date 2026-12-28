package gay.carhti.world_tweaks.mixin.client;

import gay.carhti.world_tweaks.tweaks.world.BetterHardcoreTweak;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DeathScreen.class)
public abstract class DeathScreenMixin {

    @Shadow
    @Final
    @Mutable
    private boolean hardcore;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void worldTweaks$overrideHardcoreDeathScreen(CallbackInfo ci) {
        if (!this.hardcore || !BetterHardcoreTweak.isEnabled()) {
            return;
        }

        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }

        // Keep "Spectate World" only if min_hearts == 0 and the player has no hearts left
        if (BetterHardcoreTweak.isEliminated(player.getAttributeBaseValue(Attributes.MAX_HEALTH))) {
            return;
        }

        this.hardcore = false;
    }
}
