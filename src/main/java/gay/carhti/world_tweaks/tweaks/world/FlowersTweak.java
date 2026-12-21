package gay.carhti.world_tweaks.tweaks.world;

import gay.carhti.world_tweaks.core.WorldTweaksCore;
import gay.carhti.world_tweaks.utils.Tweak;
import gay.carhti.world_tweaks.utils.TweakRegistry;

/** Scales how many flowers grow, by a configurable multiplier. */
public final class FlowersTweak {
    private FlowersTweak() {}

    public static int getMultiplier() {
        Tweak tweak = TweakRegistry.FLOWERS;
        return WorldTweaksCore.isIntegratedServerRunning()
                && tweak != null && tweak.isEnabled()
                ? tweak.getInt("multiplier", 1)
                : 1;
    }

    public static boolean isEnabled() {
        Tweak tweak = TweakRegistry.FLOWERS;
        return WorldTweaksCore.isIntegratedServerRunning()
                && tweak != null
                && tweak.isEnabled();
    }
}