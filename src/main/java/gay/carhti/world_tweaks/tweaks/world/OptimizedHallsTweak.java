package gay.carhti.world_tweaks.tweaks.world;

import gay.carhti.world_tweaks.core.WorldTweaksCore;
import gay.carhti.world_tweaks.utils.Tweak;
import gay.carhti.world_tweaks.utils.TweakRegistry;
import gay.carhti.world_tweaks.utils.TweakRegistry.OptimizedHallsMode;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.Level;

/** Cuts the villager brain-ticking cost by staggering and limiting how often villagers tick. */
public final class OptimizedHallsTweak {
    private OptimizedHallsTweak() {}

    public static boolean shouldBlockPathing(Mob mob) {
        if (!(mob instanceof Villager villager) || !WorldTweaksCore.isIntegratedServerRunning()) {
            return false;
        }
        Tweak tweak = TweakRegistry.OPTIMIZED_HALLS;
        if (tweak == null || !tweak.isEnabled()) {
            return false;
        }
        if (!tweak.getBool("disable_pathfinding", true)) {
            return false;
        }
        return matchesMode(villager, tweak);
    }

    /**
     * Whether this villager's Brain.tick() should run this game tick.
     * Static villagers (matching the Optimized Halls mode) only tick their brain
     * once every "Villager Ticking" ticks, using tickCount + entity id for phase so
     * that many villagers in a hall don't all tick on the same game tick.
     */
    public static boolean shouldTickBrainThisTick(Villager villager) {
        if (!WorldTweaksCore.isIntegratedServerRunning()) {
            return true;
        }
        Tweak tweak = TweakRegistry.OPTIMIZED_HALLS;
        if (tweak == null || !tweak.isEnabled()) {
            return true;
        }
        if (!matchesMode(villager, tweak)) {
            return true;
        }

        int interval = tweak.getInt("villager_ticking", 5);
        if (interval <= 1) {
            return true;
        }
        return (villager.tickCount + villager.getId()) % interval == 0;
    }

    /**
     * Whether this villager is optimized according to the "Mode" setting:
     * Always -> all villagers; Stand on Carpet -> only villagers standing on carpet.
     */
    private static boolean matchesMode(Villager villager, Tweak tweak) {
        OptimizedHallsMode mode = tweak.getEnum("mode", OptimizedHallsMode.ALWAYS);
        return switch (mode) {
            case ALWAYS -> true;
            case STAND_ON_CARPET -> isStandingOnCarpet(villager);
        };
    }

    private static boolean isStandingOnCarpet(Villager villager) {
        if (villager.isPassenger()) {
            return true;
        }
        Level level = villager.level();
        BlockPos feetPos = villager.blockPosition();
        return level.getBlockState(feetPos).is(BlockTags.WOOL_CARPETS)
                || level.getBlockState(feetPos.below()).is(BlockTags.WOOL_CARPETS);
    }
}