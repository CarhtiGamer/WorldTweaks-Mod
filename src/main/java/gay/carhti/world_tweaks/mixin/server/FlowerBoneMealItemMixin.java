package gay.carhti.world_tweaks.mixin.server;

import gay.carhti.world_tweaks.tweaks.world.FlowersTweak;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.SporeBlossomBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BoneMealItem.class)
public abstract class FlowerBoneMealItemMixin {
    @Inject(method = "growCrop", at = @At("HEAD"), cancellable = true)
    private static void fertilizeSmallFlower(ItemStack stack, Level level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (!FlowersTweak.isEnabled()) {
            return;
        }

        Block block = level.getBlockState(pos).getBlock();

        if (!(block instanceof FlowerBlock || block instanceof SporeBlossomBlock)) {
            return;
        }

        if (!level.isClientSide()) {
            ServerLevel serverLevel = (ServerLevel) level;
            int multiplier = FlowersTweak.getMultiplier();
            ItemStack drop = new ItemStack(block);

            for (int i = 0; i < multiplier; i++) {
                Block.popResource(serverLevel, pos, drop.copy());
            }

            stack.shrink(1);
            serverLevel.sendParticles(
                ParticleTypes.HAPPY_VILLAGER,
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                15, 0.25, 0.25, 0.25, 0.0
            );
        }

        cir.setReturnValue(true);
    }
}