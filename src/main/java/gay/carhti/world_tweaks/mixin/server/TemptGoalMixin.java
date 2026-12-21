package gay.carhti.world_tweaks.mixin.server;

import gay.carhti.world_tweaks.tweaks.world.NoAnimalTemptDelayTweak;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TemptGoal.class)
public abstract class TemptGoalMixin {
    @Shadow private int calmDown;

    @Inject(method = "stop()V", at = @At("TAIL"))
    private void worldTweaks$removeTemptDelay(CallbackInfo ci) {
        if (NoAnimalTemptDelayTweak.shouldRemoveTemptDelay()) {
            this.calmDown = 0;
        }
    }
}
