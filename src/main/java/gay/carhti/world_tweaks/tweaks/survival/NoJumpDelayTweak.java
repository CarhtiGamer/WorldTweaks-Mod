package gay.carhti.world_tweaks.tweaks.survival;

import gay.carhti.world_tweaks.core.WorldTweaksCore;
import gay.carhti.world_tweaks.utils.Tweak;
import gay.carhti.world_tweaks.utils.TweakRegistry;

/** Removes the short delay before the player is allowed to jump again. */
public final class NoJumpDelayTweak {
    private NoJumpDelayTweak() {}

    public static boolean shouldRemoveJumpDelay() {
        Tweak tweak = TweakRegistry.NO_JUMP_DELAY;
        return WorldTweaksCore.isIntegratedServerRunning()
                && tweak != null
                && tweak.isEnabled();
    }
}