package gay.carhti.world_tweaks.tweaks.visual;

import gay.carhti.world_tweaks.core.WorldTweaksCore;
import gay.carhti.world_tweaks.utils.Tweak;
import gay.carhti.world_tweaks.utils.TweakRegistry;

/** Shows player names above their heads when viewed in third person. */
public final class ThirdPersonNameTweak {
    private ThirdPersonNameTweak() {}

    public static boolean isEnabled() {
        Tweak tweak = TweakRegistry.THIRD_PERSON_NAME_TAG;
        return WorldTweaksCore.isIntegratedServerRunning()
                && tweak != null && tweak.isEnabled();
    }
}