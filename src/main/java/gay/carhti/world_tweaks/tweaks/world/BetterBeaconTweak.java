package gay.carhti.world_tweaks.tweaks.world;

import gay.carhti.world_tweaks.core.WorldTweaksCore;
import gay.carhti.world_tweaks.utils.Tweak;
import gay.carhti.world_tweaks.utils.TweakRegistry;

/** Extends a beacon's effect range and, optionally, how far it reaches in height. */
public final class BetterBeaconTweak {
    private BetterBeaconTweak() {}

    public static boolean isActive() {
        Tweak tweak = TweakRegistry.BETTER_BEACON;
        return WorldTweaksCore.isIntegratedServerRunning()
                && tweak != null
                && tweak.isEnabled();
    }

    public static double rangeForLevel(int levels) {
        Tweak tweak = TweakRegistry.BETTER_BEACON;
        int base = tweak.getInt("base_range", 20);
        int perLevel = tweak.getInt("per_level_range", 10);
        return base + perLevel * Math.max(0, levels - 1);
    }

    public static boolean isHeightExpanded() {
        return TweakRegistry.BETTER_BEACON.getBool("height_expanded", false);
    }
}
