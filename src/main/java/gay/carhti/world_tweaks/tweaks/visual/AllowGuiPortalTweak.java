package gay.carhti.world_tweaks.tweaks.visual;

import gay.carhti.world_tweaks.core.WorldTweaksCore;
import gay.carhti.world_tweaks.utils.Tweak;
import gay.carhti.world_tweaks.utils.TweakRegistry;
import net.minecraft.client.gui.screens.Screen;

/** Allows GUIs to be opened while the player is standing inside a nether portal. */
public final class AllowGuiPortalTweak {
    private AllowGuiPortalTweak() {}

    public static boolean isAllowedInPortal(Screen screen) {
        Tweak tweak = TweakRegistry.ALLOW_GUI_PORTAL;
        if (WorldTweaksCore.isIntegratedServerRunning() && tweak != null && tweak.isEnabled()) {
            return true;
        }
        return screen.isAllowedInPortal();
    }
}
