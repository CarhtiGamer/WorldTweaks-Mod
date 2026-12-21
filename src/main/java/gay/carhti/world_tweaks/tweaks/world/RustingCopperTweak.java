package gay.carhti.world_tweaks.tweaks.world;

import gay.carhti.world_tweaks.core.WorldTweaksCore;
import gay.carhti.world_tweaks.utils.Tweak;
import gay.carhti.world_tweaks.utils.TweakRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.HoneycombItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import java.util.Optional;

/**
 * Rusting Copper: use Flint & Steel on an unwaxed copper block to advance it one oxidation
 * stage, optionally consuming a little durability from the tool.
 */
public final class RustingCopperTweak {
    private static final int MIN_DURABILITY_LOSS = 2;
    private static final int MAX_DURABILITY_LOSS = 4;
    private static final int BLOCK_UPDATE_FLAGS = Block.UPDATE_ALL;

    private RustingCopperTweak() {}

    /**
     * Fabric UseBlockCallback handler: Shift-right-click a copper block with Flint & Steel to
     * advance it one oxidation stage.
     */
    public static InteractionResult onUseBlock(Player player, Level level, InteractionHand hand, BlockHitResult hitResult) {
        Tweak tweak = TweakRegistry.RUSTING_COPPER;
        if (tweak == null || !tweak.isEnabled()) {
            return InteractionResult.PASS;
        }
        if (player == null || level == null || hitResult == null || player.isSpectator() || !player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        if (!WorldTweaksCore.isIntegratedServerRunning()) {
            return InteractionResult.PASS;
        }

        // Check if holding flint and steel
        ItemStack handItem = player.getItemInHand(hand);
        if (!handItem.is(Items.FLINT_AND_STEEL)) {
            return InteractionResult.PASS;
        }

        BlockPos pos = hitResult.getBlockPos();
        BlockState state = level.getBlockState(pos);
        Block block = state.getBlock();

        // Check if the block is an unwaxed copper block that can oxidize further
        if (!(block instanceof WeatheringCopper weatheringCopper)) {
            return InteractionResult.PASS;
        }

        // Check if the block is waxed (waxed blocks cannot oxidize)
        if (isWaxed(block)) {
            return InteractionResult.PASS;
        }

        // Get the next oxidation stage
        Optional<BlockState> nextState = weatheringCopper.getNext(state);
        if (nextState.isEmpty()) {
            return InteractionResult.PASS; // Already fully oxidized
        }

        // Only process on server side
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer) {
            applyRusting(serverLevel, player, hand, pos, nextState.get(), handItem, tweak.getBool("durability", true));
        }

        return InteractionResult.SUCCESS;
    }

    /** Advances the block to its next oxidation stage, optionally consuming Flint & Steel durability. */
    private static void applyRusting(ServerLevel serverLevel, Player player, InteractionHand hand, BlockPos pos, BlockState nextState, ItemStack flintAndSteel, boolean consumeDurability) {
        if (consumeDurability) {
            int durabilityLoss = serverLevel.getRandom().nextInt(MIN_DURABILITY_LOSS, MAX_DURABILITY_LOSS + 1);
            flintAndSteel.hurtAndBreak(durabilityLoss, player, hand);
        }

        // Apply the next oxidation stage
        serverLevel.setBlock(pos, nextState, BLOCK_UPDATE_FLAGS);

        // Play sound and particles
        serverLevel.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                SoundEvents.AXE_WAX_OFF, SoundSource.BLOCKS, 0.75F, 1.25F);
        serverLevel.levelEvent(3003, pos, 0); // Wax on particles (reused for oxidation effect)
    }

    private static boolean isWaxed(Block block) {
        return HoneycombItem.WAX_OFF_BY_BLOCK.get().containsKey(block);
    }
}