package gay.carhti.world_tweaks.tweaks.world;

import gay.carhti.world_tweaks.core.WorldTweaksCore;
import gay.carhti.world_tweaks.utils.Tweak;
import gay.carhti.world_tweaks.utils.TweakRegistry;

/** Expands the Ender Chest from 27 to 54 slots, the size of a double chest. */
public final class LargerEnderChestTweak {
    private LargerEnderChestTweak() {}

    public static boolean isEnabled() {
        Tweak tweak = TweakRegistry.LARGER_ENDER_CHEST;
        return WorldTweaksCore.isIntegratedServerRunning()
                && tweak != null
                && tweak.isEnabled();
    }
}
