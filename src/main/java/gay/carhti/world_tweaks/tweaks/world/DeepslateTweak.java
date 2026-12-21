package gay.carhti.world_tweaks.tweaks.world;

import gay.carhti.world_tweaks.core.WorldTweaksCore;
import gay.carhti.world_tweaks.utils.Tweak;
import gay.carhti.world_tweaks.utils.TweakRegistry;

/** Toggles the "soft deepslate" behaviour options. */
public final class DeepslateTweak {
    private DeepslateTweak() {}

    public static boolean isEnabled() {
        Tweak tweak = TweakRegistry.DEEPSLATE_TWEAKS;
        return WorldTweaksCore.isIntegratedServerRunning()
                && tweak != null
                && tweak.isEnabled();
    }

    public static boolean isSoftDeepslateEnabled() {
        return isEnabled() && TweakRegistry.DEEPSLATE_TWEAKS.getBool("soft_deepslate", true);
    }

    public static boolean isSoftDeepslateVariantsEnabled() {
        return isEnabled() && TweakRegistry.DEEPSLATE_TWEAKS.getBool("soft_deepslate_variants", true);
    }

    public static boolean isSoftDeepslateOresEnabled() {
        return isEnabled() && TweakRegistry.DEEPSLATE_TWEAKS.getBool("soft_deepslate_ores", true);
    }
}
