package gay.carhti.world_tweaks.tweaks.survival;

import gay.carhti.world_tweaks.core.WorldTweaksCore;
import gay.carhti.world_tweaks.utils.Tweak;
import gay.carhti.world_tweaks.utils.TweakRegistry;
import gay.carhti.world_tweaks.utils.TweakRegistry.HarvestRadius;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.ArrayList;
import java.util.List;

/**
 * Right-clicking a fully grown crop with a hoe harvests the crops in the configured radius,
 * replants them in place and pops their drops. The Fortune / Unbreaking options control how
 * the harvest and the tool's durability behave.
 */
public final class AutoHarvestingTweak {
    private AutoHarvestingTweak() {}

    /**
     * Fabric UseBlockCallback handler: right-click a fully grown crop with a hoe to harvest crops
     * in the configured radius and replant them in place.
     */
    public static InteractionResult onUseBlock(Player player, Level level, InteractionHand hand, BlockHitResult hitResult) {
        if (!WorldTweaksCore.isIntegratedServerRunning()) {
            return InteractionResult.PASS;
        }
        Tweak tweak = TweakRegistry.AUTO_HARVESTING;
        if (tweak == null || !tweak.isEnabled()) {
            return InteractionResult.PASS;
        }
        if (player == null || hitResult == null || hand != InteractionHand.MAIN_HAND || player.isSpectator()) {
            return InteractionResult.PASS;
        }

        BlockPos pos = hitResult.getBlockPos();
        BlockState posState = level.getBlockState(pos);
        if (!isFullyGrownCrop(posState)) {
            return InteractionResult.PASS;
        }

        ItemStack tool = player.getItemInHand(hand);
        if (!tool.is(ItemTags.HOES)) {
            return InteractionResult.PASS;
        }

        if (level.isClientSide()) {
            // Singleplayer: the server runs in this same process and performs the swing, so skip it
            // here to avoid a double swing. Dedicated client: swing locally; the server-side swing
            // packet only reaches other players.
            if (!WorldTweaksCore.isIntegratedServerRunning() && player instanceof LocalPlayer localPlayer) {
                localPlayer.swing(hand, SwingAnimation.DEFAULT, true);
            }
            return InteractionResult.PASS; // The harvest runs on the server
        }

        if (player.level() instanceof ServerLevel) {
            // Broadcast the swing to other players (and self in singleplayer)
            player.swing(hand, SwingAnimation.DEFAULT, true);
        }
        harvestAround(level, player, pos, posState.getBlock(), tool, tweak);
        return InteractionResult.SUCCESS;
    }

    private static void harvestAround(Level level, Player player, BlockPos center, Block centerCrop, ItemStack tool, Tweak tweak) {
        HarvestRadius radius = tweak.getEnum("radius", HarvestRadius.RADIUS_1X1);
        boolean applyFortune = tweak.getBool("fortune", true);
        boolean applyUnbreaking = tweak.getBool("unbreaking", true);
        ItemStack fortuneTool = applyFortune ? tool : ItemStack.EMPTY;

        int half = radius.size() / 2;
        for (int ring = 0; ring <= half; ring++) {
            for (int dx = -ring; dx <= ring; dx++) {
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) {
                        continue; // Only the outer perimeter of this ring
                    }
                    BlockPos pos = center.offset(dx, 0, dz);
                    BlockState state = level.getBlockState(pos);
                    if (!isFullyGrownCrop(state)) {
                        continue;
                    }
                    if (tweak.getBool("same_crop_type", false) && state.getBlock() != centerCrop) {
                        continue; // Only harvest crops of the same type as the clicked crop
                    }

                    harvestCrop(level, player, pos, state, fortuneTool);

                    // Consume durability after harvesting; if the tool breaks, stop the cycle
                    if (applyUnbreaking) {
                        tool.hurtAndBreak(1, player, InteractionHand.MAIN_HAND);
                    } else {
                        applyPlainDamage(tool, player);
                    }
                    if (tool.isEmpty()) {
                        return; // Tool broke, stop the cycle
                    }
                }
            }
        }
    }

    private static void harvestCrop(Level level, Player player, BlockPos pos, BlockState state, ItemStack fortuneTool) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }

        List<ItemStack> drops = new ArrayList<>(Block.getDrops(state, serverLevel, pos,
                serverLevel.getBlockEntity(pos), player, fortuneTool));
        int total = 0;
        for (ItemStack drop : drops) {
            total += drop.getCount();
        }

        if (total > 1) {
            removeOneReplantItem(drops, state.getBlock());
            serverLevel.setBlock(pos, replantState(state), Block.UPDATE_CLIENTS);
        } else {
            serverLevel.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }

        for (ItemStack drop : drops) {
            if (!drop.isEmpty()) {
                Block.popResource(serverLevel, pos, drop);
            }
        }

        // Play the crop's own block break sound at its position
        serverLevel.playSound(
                null,
                pos.getX() + 0.5,
                pos.getY() + 0.5,
                pos.getZ() + 0.5,
                SoundEvents.CROP_BREAK,
                SoundSource.BLOCKS,
                1.0F,
                1.0F
        );
    }

    private static boolean isFullyGrownCrop(BlockState state) {
        if (state.getBlock() instanceof CropBlock crop) {
            return crop.isMaxAge(state);
        }
        if (state.getBlock() instanceof NetherWartBlock) {
            return state.getValue(NetherWartBlock.AGE) >= NetherWartBlock.MAX_AGE;
        }
        return false;
    }

    private static BlockState replantState(BlockState state) {
        if (state.getBlock() instanceof CropBlock crop) {
            return crop.getStateForAge(0);
        }
        if (state.getBlock() instanceof NetherWartBlock) {
            return state.setValue(NetherWartBlock.AGE, 0);
        }
        return Blocks.AIR.defaultBlockState();
    }

    /**
     * Consumes 1 drop item for the replanted crop, preferring the item that can actually replant
     * the crop (its seed).
     */
    private static void removeOneReplantItem(List<ItemStack> drops, Block cropBlock) {
        int fallback = -1;
        for (int i = 0; i < drops.size(); i++) {
            ItemStack stack = drops.get(i);
            if (stack.getCount() <= 0) {
                continue;
            }
            if (fallback == -1) {
                fallback = i;
            }
            if (stack.getItem() instanceof BlockItem blockItem && blockItem.getBlock() == cropBlock) {
                stack.shrink(1);
                return;
            }
        }
        if (fallback != -1) {
            drops.get(fallback).shrink(1);
        }
    }

    /**
     * Durability consumption without the Unbreaking roll.
     */
    private static void applyPlainDamage(ItemStack tool, Player player) {
        if (!tool.isDamageableItem() || player.getAbilities().instabuild) {
            return;
        }
        int newDamage = tool.getDamageValue() + 1;
        tool.setDamageValue(newDamage);
        if (tool.isBroken()) {
            tool.shrink(1);
        }
    }
}

