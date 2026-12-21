package gay.carhti.world_tweaks.mixin.server;

import gay.carhti.world_tweaks.core.WorldTweaksCore;
import gay.carhti.world_tweaks.tweaks.utility.TranscendingTridentTweak;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.TridentItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Entity.class, priority = 1001)
public abstract class EntityRiptideMixin {

    @Inject(method = "isInWaterOrRain()Z", at = @At("RETURN"), cancellable = true)
    private void worldTweaks$allowRiptideOnDryLand(CallbackInfoReturnable<Boolean> cir) {
        if (!WorldTweaksCore.isIntegratedServerRunning()) {
            return;
        }
        // If vanilla already returns true (player is in water/rain), do nothing
        if (cir.getReturnValue()) {
            return;
        }

        // Only apply to players
        Entity entity = (Entity) (Object) this;
        if (!(entity instanceof Player player)) {
            return;
        }

        // Check if player holds a Trident (in either hand)
        if (!(player.getMainHandItem().getItem() instanceof TridentItem) 
                && !(player.getOffhandItem().getItem() instanceof TridentItem)) {
            return;
        }

        // Check ground check (uses cached config)
        if (!TranscendingTridentTweak.canUseRiptideAtCurrentHeight(player)) {
            return;
        }

        // Check if holding riptide item (water bucket) or if requirement is disabled
        if (!TranscendingTridentTweak.requireWaterBucket() || TranscendingTridentTweak.isHoldingRiptideItem(player)) {
            cir.setReturnValue(true);
        }
    }
}