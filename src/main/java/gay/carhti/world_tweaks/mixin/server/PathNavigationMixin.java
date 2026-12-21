package gay.carhti.world_tweaks.mixin.server;

import gay.carhti.world_tweaks.tweaks.world.OptimizedHallsTweak;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.pathfinder.Path;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PathNavigation.class)
public abstract class PathNavigationMixin {
    @Shadow
    @Final
    protected Mob mob;

    @Shadow
    protected Path path;

    @Shadow
    public abstract void stop();

    @Inject(method = "createPath(Lnet/minecraft/core/BlockPos;I)Lnet/minecraft/world/level/pathfinder/Path;", at = @At("HEAD"), cancellable = true)
    private void worldTweaks$blockVillagerCreatePathPos(BlockPos pos, int accuracy, CallbackInfoReturnable<Path> cir) {
        if (OptimizedHallsTweak.shouldBlockPathing(this.mob)) {
            cir.setReturnValue(null);
        }
    }

    @Inject(method = "createPath(Lnet/minecraft/world/entity/Entity;I)Lnet/minecraft/world/level/pathfinder/Path;", at = @At("HEAD"), cancellable = true)
    private void worldTweaks$blockVillagerCreatePathEntity(Entity entity, int accuracy, CallbackInfoReturnable<Path> cir) {
        if (OptimizedHallsTweak.shouldBlockPathing(this.mob)) {
            cir.setReturnValue(null);
        }
    }

    @Inject(method = "moveTo(DDDD)Z", at = @At("HEAD"), cancellable = true)
    private void worldTweaks$blockVillagerMoveToCoords(double x, double y, double z, double speedModifier,
                                                       CallbackInfoReturnable<Boolean> cir) {
        if (OptimizedHallsTweak.shouldBlockPathing(this.mob)) {
            this.stop();
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "moveTo(Lnet/minecraft/world/entity/Entity;D)Z", at = @At("HEAD"), cancellable = true)
    private void worldTweaks$blockVillagerMoveToEntity(Entity entity, double speedModifier,
                                                       CallbackInfoReturnable<Boolean> cir) {
        if (OptimizedHallsTweak.shouldBlockPathing(this.mob)) {
            this.stop();
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "moveTo(Lnet/minecraft/world/level/pathfinder/Path;D)Z", at = @At("HEAD"), cancellable = true)
    private void worldTweaks$blockVillagerMoveToPath(Path newPath, double speedModifier,
                                                     CallbackInfoReturnable<Boolean> cir) {
        if (OptimizedHallsTweak.shouldBlockPathing(this.mob)) {
            this.stop();
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void worldTweaks$blockVillagerNavigationTick(CallbackInfo ci) {
        if (OptimizedHallsTweak.shouldBlockPathing(this.mob)) {
            if (this.path != null) {
                this.stop();
            }
            ci.cancel();
        }
    }
}
