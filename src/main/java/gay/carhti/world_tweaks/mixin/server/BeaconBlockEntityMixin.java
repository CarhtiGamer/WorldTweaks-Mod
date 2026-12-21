package gay.carhti.world_tweaks.mixin.server;

import gay.carhti.world_tweaks.tweaks.world.BetterBeaconTweak;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Replaces the effect range used by BeaconBlockEntity.applyEffects:
 * vanilla computes "levels * 10 + 10"; the tweak computes
 * base_range + per_level_range * (levels - 1), optionally expanded down to the world bottom.
 */
@Mixin(BeaconBlockEntity.class)
public abstract class BeaconBlockEntityMixin {
    @Redirect(method = "applyEffects(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;ILnet/minecraft/core/Holder;Lnet/minecraft/core/Holder;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/AABB;inflate(D)Lnet/minecraft/world/phys/AABB;"))
    private static AABB worldTweaks$beaconRange(AABB box, double amount, Level level, BlockPos worldPosition,
            int levels, Holder<MobEffect> primaryPower, Holder<MobEffect> secondaryPower) {
        if (!BetterBeaconTweak.isActive()) {
            return box.inflate(amount);
        }
        AABB bb = box.inflate(BetterBeaconTweak.rangeForLevel(levels));
        return BetterBeaconTweak.isHeightExpanded()
                ? bb.expandTowards(0.0, level.getMinY(), 0.0)
                : bb;
    }
}
