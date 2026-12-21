package gay.carhti.world_tweaks.mixin.client;

import gay.carhti.world_tweaks.tweaks.visual.AllowGuiPortalTweak;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
    @Redirect(method = "handlePortalTransitionEffect",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;isAllowedInPortal()Z"))
    private boolean worldTweaks$allowGuiInPortal(Screen screen) {
        return AllowGuiPortalTweak.isAllowedInPortal(screen);
    }
}
