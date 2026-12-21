package gay.carhti.world_tweaks.tweaks.world;

import gay.carhti.world_tweaks.core.WorldTweaksCore;
import gay.carhti.world_tweaks.utils.Tweak;
import gay.carhti.world_tweaks.utils.TweakRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.LevelAccessor;

/** Stops slimes from spawning on "slime chunks". */
public final class NoSlimeChunkTweak {
    private NoSlimeChunkTweak() {}

    public static boolean shouldBlockSlimeChunkSpawn(LevelAccessor level, EntitySpawnReason spawnReason, BlockPos pos) {
        Tweak tweak = TweakRegistry.NO_SLIME_CHUNK;
        if (level == null || pos == null || !WorldTweaksCore.isIntegratedServerRunning()
                || tweak == null || !tweak.isEnabled()) {
            return false;
        }
        boolean naturalSpawn = spawnReason == EntitySpawnReason.NATURAL
                || spawnReason == EntitySpawnReason.CHUNK_GENERATION;
        // Slime chunk spawns only occur below Y=40; swamp surface spawns occur between Y=51 and Y=69
        return naturalSpawn && pos.getY() < 40;
    }
}