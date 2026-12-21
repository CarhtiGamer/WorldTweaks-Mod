package gay.carhti.world_tweaks.mixin.client;

import gay.carhti.world_tweaks.tweaks.utility.AutoToolTweak;
import gay.carhti.world_tweaks.tweaks.utility.ElytraHotSwapTweak;
import gay.carhti.world_tweaks.tweaks.utility.MaceAttackTweak;
import gay.carhti.world_tweaks.tweaks.utility.SafetyThresholdTweak;
import gay.carhti.world_tweaks.tweaks.survival.FastMiningTweak;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin {
    @Unique
    private int worldTweaks$attackPreviousSlot = -1;

    @Shadow
    private int destroyDelay;

    @Shadow
    protected abstract void ensureHasSentCarriedItem();

    @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
    private void worldTweaks$onBeforeAttack(Player player, Entity target, CallbackInfo ci) {
        this.worldTweaks$attackPreviousSlot = -1;

        int macePrev = MaceAttackTweak.beforeAttack(player, target);
        if (macePrev != MaceAttackTweak.NO_SWAP) {
            this.worldTweaks$attackPreviousSlot = macePrev;
        }

        if (SafetyThresholdTweak.shouldCancelAttack(player, target)) {
            if (this.worldTweaks$attackPreviousSlot != -1 && player != null) {
                MaceAttackTweak.cancelSwap(player, this.worldTweaks$attackPreviousSlot);
                this.worldTweaks$attackPreviousSlot = -1;
            }
            ci.cancel();
        }
    }

    @Inject(method = "attack", at = @At("RETURN"))
    private void worldTweaks$onAfterAttack(Player player, Entity target, CallbackInfo ci) {
        int prevSlot = this.worldTweaks$attackPreviousSlot;
        this.worldTweaks$attackPreviousSlot = -1;

        if (prevSlot != -1 && player != null) {
            MaceAttackTweak.afterAttack(player, prevSlot, this::ensureHasSentCarriedItem);
        }
    }

    @Inject(method = "startDestroyBlock", at = @At("HEAD"), cancellable = true)
    private void worldTweaks$onStartDestroyBlock(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> cir) {
        AutoToolTweak.onStartMining(pos, this::ensureHasSentCarriedItem);
        if (SafetyThresholdTweak.shouldCancelMine(pos)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "startDestroyBlock", at = @At("RETURN"))
    private void worldTweaks$afterStartDestroyBlock(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> cir) {
        this.destroyDelay = FastMiningTweak.clampDestroyDelay(this.destroyDelay);
    }

    @Inject(method = "continueDestroyBlock", at = @At("HEAD"), cancellable = true)
    private void worldTweaks$onContinueDestroyBlock(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> cir) {
        this.destroyDelay = FastMiningTweak.clampDestroyDelay(this.destroyDelay);
        AutoToolTweak.onContinueMining(pos, this::ensureHasSentCarriedItem);
        if (SafetyThresholdTweak.shouldCancelMine(pos)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "continueDestroyBlock", at = @At("RETURN"))
    private void worldTweaks$afterContinueDestroyBlock(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> cir) {
        this.destroyDelay = FastMiningTweak.clampDestroyDelay(this.destroyDelay);
    }

    @Inject(method = "stopDestroyBlock", at = @At("HEAD"))
    private void worldTweaks$onStopDestroyBlock(CallbackInfo ci) {
        AutoToolTweak.onStopMining();
    }

    @Inject(method = "useItem", at = @At("HEAD"), cancellable = true)
    private void worldTweaks$onUseItem(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        if (ElytraHotSwapTweak.onUseItem(player, hand)) {
            cir.setReturnValue(InteractionResult.CONSUME);
            return;
        }
        if (SafetyThresholdTweak.shouldCancelUseItem(player, hand)) {
            cir.setReturnValue(InteractionResult.FAIL);
        }
    }

    @Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
    private void worldTweaks$onUseItemOn(LocalPlayer player, InteractionHand hand, BlockHitResult hitResult,
                                         CallbackInfoReturnable<InteractionResult> cir) {
        if (ElytraHotSwapTweak.onUseItemOn(player, hand, hitResult)) {
            cir.setReturnValue(InteractionResult.CONSUME);
            return;
        }
        if (SafetyThresholdTweak.shouldCancelUseItemOn(player, hand, hitResult)) {
            cir.setReturnValue(InteractionResult.FAIL);
        }
    }
}