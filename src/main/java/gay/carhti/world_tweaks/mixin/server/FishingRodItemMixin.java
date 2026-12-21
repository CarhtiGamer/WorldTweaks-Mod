package gay.carhti.world_tweaks.mixin.server;

import gay.carhti.world_tweaks.tweaks.survival.RemotePlateManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FishingRodItem.class)
public abstract class FishingRodItemMixin {
    @Inject(method = "use", at = @At("HEAD"))
    private void worldTweaks$onUseFishingRod(Level level, Player player, InteractionHand hand,
                                             CallbackInfoReturnable<InteractionResult> cir) {
        // Trigger only when reeling in an active bobber on the server
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer && serverPlayer.fishing != null) {
            RemotePlateManager.onFishingRodReel(serverPlayer, serverPlayer.getItemInHand(hand));
        }
    }
}