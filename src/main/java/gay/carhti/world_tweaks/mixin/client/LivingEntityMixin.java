package gay.carhti.world_tweaks.mixin.client;

import gay.carhti.world_tweaks.tweaks.survival.NoJumpDelayTweak;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Shadow
    private int noJumpDelay;

    @Inject(method = "aiStep", at = @At("HEAD"))
    private void worldTweaks$onAiStep(CallbackInfo ci) {
        if ((Object) this == Minecraft.getInstance().player && NoJumpDelayTweak.shouldRemoveJumpDelay()) {
            this.noJumpDelay = 0;
        }
    }
}