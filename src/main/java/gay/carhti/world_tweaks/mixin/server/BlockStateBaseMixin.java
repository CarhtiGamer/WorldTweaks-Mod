package gay.carhti.world_tweaks.mixin.server;

import gay.carhti.world_tweaks.tweaks.world.DeepslateTweak;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;

@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class BlockStateBaseMixin {

    @Shadow
    public abstract Block getBlock();

    private static volatile Set<Block> DEEPSLATE_VARIANTS;
    private static volatile Set<Block> DEEPSLATE_ORES;

    @Unique
    private static Set<Block> getDeepslateVariants() {
        Set<Block> set = DEEPSLATE_VARIANTS;
        if (set == null) {
            set = Set.of(
                    Blocks.COBBLED_DEEPSLATE_STAIRS,
                    Blocks.COBBLED_DEEPSLATE_SLAB,
                    Blocks.COBBLED_DEEPSLATE_WALL,
                    Blocks.POLISHED_DEEPSLATE,
                    Blocks.POLISHED_DEEPSLATE_STAIRS,
                    Blocks.POLISHED_DEEPSLATE_SLAB,
                    Blocks.POLISHED_DEEPSLATE_WALL,
                    Blocks.DEEPSLATE_TILES,
                    Blocks.DEEPSLATE_TILE_STAIRS,
                    Blocks.DEEPSLATE_TILE_SLAB,
                    Blocks.DEEPSLATE_TILE_WALL,
                    Blocks.CRACKED_DEEPSLATE_TILES,
                    Blocks.DEEPSLATE_BRICKS,
                    Blocks.DEEPSLATE_BRICK_STAIRS,
                    Blocks.DEEPSLATE_BRICK_SLAB,
                    Blocks.DEEPSLATE_BRICK_WALL,
                    Blocks.CRACKED_DEEPSLATE_BRICKS,
                    Blocks.CHISELED_DEEPSLATE
            );
            DEEPSLATE_VARIANTS = set;
        }
        return set;
    }

    @Unique
    private static Set<Block> getDeepslateOres() {
        Set<Block> set = DEEPSLATE_ORES;
        if (set == null) {
            set = Set.of(
                    Blocks.DEEPSLATE_COAL_ORE,
                    Blocks.DEEPSLATE_IRON_ORE,
                    Blocks.DEEPSLATE_GOLD_ORE,
                    Blocks.DEEPSLATE_REDSTONE_ORE,
                    Blocks.DEEPSLATE_LAPIS_ORE,
                    Blocks.DEEPSLATE_DIAMOND_ORE,
                    Blocks.DEEPSLATE_EMERALD_ORE,
                    Blocks.DEEPSLATE_COPPER_ORE
            );
            DEEPSLATE_ORES = set;
        }
        return set;
    }

    @Inject(method = "getDestroySpeed", at = @At("HEAD"), cancellable = true)
    private void worldTweaks$modifyDeepslateDestroySpeed(BlockGetter level, BlockPos pos, CallbackInfoReturnable<Float> cir) {
        if (!DeepslateTweak.isEnabled()) {
            return;
        }

        Block block = this.getBlock();

        if (DeepslateTweak.isSoftDeepslateEnabled()) {
            if (block == Blocks.DEEPSLATE) {
                cir.setReturnValue(1.5F);
                return;
            }
            if (block == Blocks.COBBLED_DEEPSLATE) {
                cir.setReturnValue(2.0F);
                return;
            }
        }

        if (DeepslateTweak.isSoftDeepslateVariantsEnabled()
                && getDeepslateVariants().contains(block)) {
            cir.setReturnValue(2.0F);
            return;
        }

        if (DeepslateTweak.isSoftDeepslateOresEnabled()
                && getDeepslateOres().contains(block)) {
            cir.setReturnValue(3.0F);
        }
    }
}
