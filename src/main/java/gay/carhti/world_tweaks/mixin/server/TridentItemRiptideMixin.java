package gay.carhti.world_tweaks.mixin.server;

import gay.carhti.world_tweaks.tweaks.utility.TranscendingTridentTweak;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TridentItem.class, priority = 1001)
public abstract class TridentItemRiptideMixin {

    @ModifyConstant(method = "releaseUsing", constant = @Constant(intValue = 10))
    private int worldTweaks$modifyRiptideUseDuration(int useDuration, ItemStack itemStack, Level level, LivingEntity livingEntity, int remainingTime) {
        if (!TranscendingTridentTweak.isRiptideTrident(itemStack, livingEntity)) {
            return useDuration;
        }
        // Vanilla default is 10 ticks (0.5 seconds)
        return 10;
    }

    @Inject(method = "releaseUsing", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;startAutoSpinAttack(IFLnet/minecraft/world/item/ItemStack;)V"))
    private void worldTweaks$onRiptideLaunch(ItemStack itemStack, Level level, LivingEntity livingEntity, int remainingTime, CallbackInfoReturnable<Boolean> cir) {
        if (!(livingEntity instanceof Player player)) {
            return;
        }
        
        if (!TranscendingTridentTweak.isRiptideTrident(itemStack, player)) {
            return;
        }
        
        TranscendingTridentTweak.boostRiptideLaunch(player, itemStack);
    }
}