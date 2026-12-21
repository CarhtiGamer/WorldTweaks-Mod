package gay.carhti.world_tweaks.mixin.server;

import gay.carhti.world_tweaks.tweaks.world.FireproofArmorStandTweak;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.decoration.ArmorStand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ArmorStand.class)
public abstract class ArmorStandMixin {
    @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
    private void worldTweaks$preventArmorStandFireDamage(ServerLevel level, DamageSource source, float damage,
                                                         CallbackInfoReturnable<Boolean> cir) {
        if (FireproofArmorStandTweak.shouldCancelFireDamage(source)) {
            ((ArmorStand) (Object) this).clearFire();
            cir.setReturnValue(false);
        }
    }
}