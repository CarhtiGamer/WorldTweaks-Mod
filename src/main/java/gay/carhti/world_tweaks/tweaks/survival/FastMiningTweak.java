package gay.carhti.world_tweaks.tweaks.survival;

import gay.carhti.world_tweaks.core.WorldTweaksCore;
import gay.carhti.world_tweaks.utils.Tweak;
import gay.carhti.world_tweaks.utils.TweakRegistry;
import net.minecraft.world.entity.player.Player;

/**
 * Fast Mining: caps the global block-break delay and can remove the vanilla 5x slowdown that
 * applies to mining while airborne.
 */
public final class FastMiningTweak {
    private FastMiningTweak() {}

    /** Caps the remaining block-break delay to the configured global mining delay. */
    public static int clampDestroyDelay(int currentDelay) {
        Tweak tweak = TweakRegistry.FAST_MINING;
        if (tweak == null || !tweak.isEnabled() || !WorldTweaksCore.isIntegratedServerRunning()) {
            return currentDelay;
        }
        return Math.min(currentDelay, tweak.getInt("global_mining_delay", 0));
    }

    /**
     * When the "Flight Mining Penalty" option is disabled, removes the vanilla 5x slowdown
     * applied to mining while airborne so the player mines at full speed in the air.
     */
    public static float adjustDestroySpeed(Player player, float speed) {
        if (speed <= 0.0f || player == null || player.onGround()) {
            return speed;
        }
        if (!WorldTweaksCore.isIntegratedServerRunning()) {
            return speed;
        }
        Tweak tweak = TweakRegistry.FAST_MINING;
        if (tweak == null || !tweak.isEnabled()) {
            return speed;
        }
        if (!tweak.getBool("flight_mining_penalty", true)) {
            return speed * 5.0f;
        }
        return speed;
    }
}