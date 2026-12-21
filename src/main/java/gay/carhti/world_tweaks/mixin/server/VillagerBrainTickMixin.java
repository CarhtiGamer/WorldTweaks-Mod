package gay.carhti.world_tweaks.mixin.server;

import gay.carhti.world_tweaks.tweaks.world.OptimizedHallsTweak;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.npc.villager.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Throttles Villager.customServerAiStep()'s Brain.tick() call for static villagers
 * flagged by Optimized Halls, instead of running the full brain every game tick.
 * Only the brain tick is skipped; the rest of customServerAiStep() (reputation
 * events, raid particles, trade cleanup) still runs normally.
 */
@Mixin(Villager.class)
public abstract class VillagerBrainTickMixin {

    @Redirect(
            method = "customServerAiStep(Lnet/minecraft/server/level/ServerLevel;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/ai/Brain;tick(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;)V")
    )
    private void worldTweaks$throttleBrainTick(Brain<Villager> brain, ServerLevel level, LivingEntity body) {
        if (OptimizedHallsTweak.shouldTickBrainThisTick((Villager) (Object) this)) {
            brain.tick(level, (Villager) body);
        }
    }
}
