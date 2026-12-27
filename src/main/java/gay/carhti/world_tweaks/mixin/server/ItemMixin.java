package gay.carhti.world_tweaks.mixin.server;

import gay.carhti.world_tweaks.tweaks.world.BetterHardcoreTweak;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Item.class)
public abstract class ItemMixin {

    @Inject(method = "finishUsingItem", at = @At("HEAD"))
    private void worldTweaks$onFinishUsingItem(
            ItemStack itemStack,
            Level level,
            LivingEntity livingEntity,
            CallbackInfoReturnable<ItemStack> cir
    ) {
        if (level.isClientSide() || !(livingEntity instanceof ServerPlayer serverPlayer)) {
            return;
        }

        BetterHardcoreTweak.onItemFinishedUsing(serverPlayer, itemStack);
    }
}
