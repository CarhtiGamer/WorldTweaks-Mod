package gay.carhti.world_tweaks.tweaks.world;

import gay.carhti.world_tweaks.core.WorldTweaksCore;
import gay.carhti.world_tweaks.utils.Tweak;
import gay.carhti.world_tweaks.utils.TweakRegistry;

/** Prevents farmland from being trampled by entities. */
public final class AntiTrampledTweak {
    private AntiTrampledTweak() {}

    public static boolean shouldPreventFarmlandTrample() {
        Tweak tweak = TweakRegistry.ANTI_TRAMPLED;
        return WorldTweaksCore.isIntegratedServerRunning()
                && tweak != null
                && tweak.isEnabled();
    }
}