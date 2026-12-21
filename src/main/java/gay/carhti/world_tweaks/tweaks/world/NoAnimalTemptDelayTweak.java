package gay.carhti.world_tweaks.tweaks.world;

import gay.carhti.world_tweaks.core.WorldTweaksCore;
import gay.carhti.world_tweaks.utils.Tweak;
import gay.carhti.world_tweaks.utils.TweakRegistry;

public final class NoAnimalTemptDelayTweak {
    private NoAnimalTemptDelayTweak() {}

    public static boolean shouldRemoveTemptDelay() {
        Tweak tweak = TweakRegistry.NO_ANIMAL_TEMPT_DELAY;
        return WorldTweaksCore.isIntegratedServerRunning()
                && tweak != null
                && tweak.isEnabled();
    }
}
