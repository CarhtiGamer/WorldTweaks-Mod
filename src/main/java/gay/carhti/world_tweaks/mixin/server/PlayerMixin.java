package gay.carhti.world_tweaks.mixin.server;

import gay.carhti.world_tweaks.tweaks.survival.FastMiningTweak;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerMixin {
    @Inject(method = "getDestroySpeed", at = @At("RETURN"), cancellable = true)
    private void worldTweaks$onGetDestroySpeed(BlockState state, CallbackInfoReturnable<Float> cir) {
        float original = cir.getReturnValue();
        float adjusted = FastMiningTweak.adjustDestroySpeed((Player) (Object) this, original);
        if (adjusted != original) {
            cir.setReturnValue(adjusted);
        }
    }
}