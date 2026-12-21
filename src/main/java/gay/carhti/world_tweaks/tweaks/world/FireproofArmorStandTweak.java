package gay.carhti.world_tweaks.tweaks.world;

import gay.carhti.world_tweaks.core.WorldTweaksCore;
import gay.carhti.world_tweaks.utils.Tweak;
import gay.carhti.world_tweaks.utils.TweakRegistry;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;

/** Makes armor stands immune to fire and ignition. */
public final class FireproofArmorStandTweak {
    private FireproofArmorStandTweak() {}

    public static boolean isEnabled() {
        Tweak tweak = TweakRegistry.FIREPROOF_ARMOR_STAND;
        return WorldTweaksCore.isIntegratedServerRunning()
                && tweak != null
                && tweak.isEnabled();
    }

    public static boolean shouldCancelFireDamage(DamageSource source) {
        if (!isEnabled() || source == null) {
            return false;
        }
        return source.is(DamageTypeTags.IS_FIRE)
                || source.is(DamageTypeTags.IGNITES_ARMOR_STANDS)
                || source.is(DamageTypeTags.BURNS_ARMOR_STANDS);
    }
}