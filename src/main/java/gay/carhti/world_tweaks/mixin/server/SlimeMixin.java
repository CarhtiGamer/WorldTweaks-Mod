package gay.carhti.world_tweaks.mixin.server;

import gay.carhti.world_tweaks.tweaks.world.NoSlimeChunkTweak;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Slime.class)
public abstract class SlimeMixin {
    @Inject(method = "checkSlimeSpawnRules", at = @At("HEAD"), cancellable = true)
    private static void worldTweaks$blockSlimeChunkSpawns(EntityType<Slime> type, LevelAccessor level,
                                                          EntitySpawnReason spawnReason, BlockPos pos,
                                                          RandomSource random, CallbackInfoReturnable<Boolean> cir) {
        if (NoSlimeChunkTweak.shouldBlockSlimeChunkSpawn(level, spawnReason, pos)) {
            cir.setReturnValue(false);
        }
    }
}