package gay.carhti.world_tweaks.mixin.server;

import gay.carhti.world_tweaks.tweaks.survival.InstantBoatPickupTweak;
import gay.carhti.world_tweaks.tweaks.survival.RemotePlateManager;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityServerMixin {
    @Unique
    private AbstractBoat worldTweaks$dismountedBoat = null;

    @Unique
    private RemotePlateManager.RemotePlateLink worldTweaks$pendingTotemLink = null;

    @Unique
    private ItemStack worldTweaks$pendingTotemStack = ItemStack.EMPTY;

    @Inject(method = "checkTotemDeathProtection", at = @At("HEAD"))
    private void worldTweaks$captureTotemLink(DamageSource source, CallbackInfoReturnable<Boolean> cir) {
        this.worldTweaks$pendingTotemLink = null;
        this.worldTweaks$pendingTotemStack = ItemStack.EMPTY;
        if (!((Object) this instanceof ServerPlayer serverPlayer)) {
            return;
        }
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = serverPlayer.getItemInHand(hand);
            if (stack.has(DataComponents.DEATH_PROTECTION)) {
                RemotePlateManager.RemotePlateLink link = RemotePlateManager.readLink(stack);
                if (link != null) {
                    this.worldTweaks$pendingTotemLink = link;
                    this.worldTweaks$pendingTotemStack = stack;
                }
                break;
            }
        }
    }

    @Inject(method = "checkTotemDeathProtection", at = @At("RETURN"))
    private void worldTweaks$triggerTotemLink(DamageSource source, CallbackInfoReturnable<Boolean> cir) {
        RemotePlateManager.RemotePlateLink link = this.worldTweaks$pendingTotemLink;
        ItemStack stack = this.worldTweaks$pendingTotemStack;
        this.worldTweaks$pendingTotemLink = null;
        this.worldTweaks$pendingTotemStack = ItemStack.EMPTY;

        if (Boolean.TRUE.equals(cir.getReturnValue()) && link != null
                && (Object) this instanceof ServerPlayer serverPlayer) {
            RemotePlateManager.onTotemPopped(serverPlayer, link, stack);
        }
    }

    @Inject(method = "stopRiding", at = @At("HEAD"))
    private void worldTweaks$onBeforeStopRiding(CallbackInfo ci) {
        this.worldTweaks$dismountedBoat = null;
        if ((Object) this instanceof ServerPlayer serverPlayer) {
            this.worldTweaks$dismountedBoat = InstantBoatPickupTweak.captureBoatOnDismount(serverPlayer);
        }
    }

    @Inject(method = "stopRiding", at = @At("RETURN"))
    private void worldTweaks$onAfterStopRiding(CallbackInfo ci) {
        AbstractBoat boat = this.worldTweaks$dismountedBoat;
        this.worldTweaks$dismountedBoat = null;
        if (boat != null && (Object) this instanceof ServerPlayer serverPlayer) {
            InstantBoatPickupTweak.pickupCapturedBoat(serverPlayer, boat);
        }
    }
}