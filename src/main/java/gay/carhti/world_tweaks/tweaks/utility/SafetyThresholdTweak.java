package gay.carhti.world_tweaks.tweaks.utility;

import gay.carhti.world_tweaks.tweaks.survival.RemotePlateManager;
import gay.carhti.world_tweaks.core.WorldTweaksCore;
import gay.carhti.world_tweaks.utils.Tweak;
import gay.carhti.world_tweaks.utils.TweakRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BasePressurePlateBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Safety Threshold: cancels durability-consuming actions (mining, attacking, using items)
 * once a held tool's remaining durability drops to a configured threshold, and optionally
 * warns the player.
 */
public final class SafetyThresholdTweak {
    private static final long WARNING_COOLDOWN_MS = 1200L;

    private static long lastWarningMs = 0L;
    private static boolean inDangerZone = false;

    private SafetyThresholdTweak() {}

    /**
     * Checks whether starting or continuing to mine a block should be canceled to save tool durability.
     */
    public static boolean shouldCancelMine(BlockPos pos) {
        Tweak tweak = TweakRegistry.SAFETY_THRESHOLD;
        if (tweak == null || !tweak.isEnabled() || !WorldTweaksCore.isIntegratedServerRunning()) {
            return false;
        }

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        Level level = mc.level;
        if (player == null || level == null || player.getAbilities().instabuild || player.isSpectator()) {
            return false;
        }

        // Instant-break blocks (hardness == 0) do not consume tool durability
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.getDestroySpeed(level, pos) <= 0.0f) {
            return false;
        }

        ItemStack held = player.getMainHandItem();
        if (isProtected(held, tweak)) {
            notifyProtected(mc, player, held, tweak);
            return true;
        }
        return false;
    }

    /**
     * Checks whether attacking an entity should be canceled to save weapon/tool durability.
     */
    public static boolean shouldCancelAttack(Player player, Entity target) {
        Tweak tweak = TweakRegistry.SAFETY_THRESHOLD;
        if (tweak == null || !tweak.isEnabled() || !WorldTweaksCore.isIntegratedServerRunning()) {
            return false;
        }

        Minecraft mc = Minecraft.getInstance();
        if (player == null || player != mc.player || target == null
                || player.getAbilities().instabuild || player.isSpectator()) {
            return false;
        }

        ItemStack held = player.getMainHandItem();
        if (isProtected(held, tweak)) {
            notifyProtected(mc, (LocalPlayer) player, held, tweak);
            return true;
        }
        return false;
    }

    /**
     * Checks whether using an item in air (bow, fishing rod, trident, crossbow, etc.) should be canceled.
     */
    public static boolean shouldCancelUseItem(Player player, InteractionHand hand) {
        Tweak tweak = TweakRegistry.SAFETY_THRESHOLD;
        if (tweak == null || !tweak.isEnabled() || !WorldTweaksCore.isIntegratedServerRunning()) {
            return false;
        }

        Minecraft mc = Minecraft.getInstance();
        if (player == null || player != mc.player
                || player.getAbilities().instabuild || player.isSpectator()) {
            return false;
        }

        ItemStack stack = player.getItemInHand(hand);
        if (stack.has(DataComponents.EQUIPPABLE) || stack.has(DataComponents.BLOCKS_ATTACKS)) {
            return false;
        }
        if (isLinkedFishingRod(stack)) {
            return false;
        }

        if (isProtected(stack, tweak)) {
            notifyProtected(mc, (LocalPlayer) player, stack, tweak);
            return true;
        }
        return false;
    }

    /**
     * Checks whether right-clicking a block (stripping logs, tilling, pathing, flint & steel, shears, etc.)
     * should be canceled. Interactive blocks (chests, doors, workstations) remain usable when not sneaking.
     */
    public static boolean shouldCancelUseItemOn(LocalPlayer player, InteractionHand hand, BlockHitResult hitResult) {
        Tweak tweak = TweakRegistry.SAFETY_THRESHOLD;
        if (tweak == null || !tweak.isEnabled() || !WorldTweaksCore.isIntegratedServerRunning()) {
            return false;
        }

        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (player == null || player != mc.player || level == null
                || player.getAbilities().instabuild || player.isSpectator()) {
            return false;
        }

        ItemStack stack = player.getItemInHand(hand);
        if (stack.has(DataComponents.EQUIPPABLE) || stack.has(DataComponents.BLOCKS_ATTACKS)) {
            return false;
        }

        if (hitResult != null && !player.isSecondaryUseActive() && isInteractiveBlock(level, hitResult.getBlockPos())) {
            return false;
        }

        // Shift-clicking a pressure plate with a fishing rod links it; never block the linking action
        if (hitResult != null && player.isSecondaryUseActive() && stack.getItem() instanceof FishingRodItem
                && level.getBlockState(hitResult.getBlockPos()).getBlock() instanceof BasePressurePlateBlock) {
            return false;
        }

        if (isProtected(stack, tweak)) {
            notifyProtected(mc, player, stack, tweak);
            return true;
        }
        return false;
    }

    /**
     * True when the stack is a Fishing Rod carrying a remote plate binding, which is exempt from the threshold.
     */
    private static boolean isLinkedFishingRod(ItemStack stack) {
        return stack.getItem() instanceof FishingRodItem && RemotePlateManager.readLink(stack) != null;
    }

    /**
     * True when the item's remaining durability is at or below the configured threshold,
     * or when the next damage point would break it.
     */
    public static boolean isProtected(ItemStack stack, Tweak tweak) {
        if (stack.isEmpty() || !stack.isDamageableItem()) {
            return false;
        }
        int maxDamage = stack.getMaxDamage();
        if (maxDamage <= 0) {
            return false;
        }
        int remaining = maxDamage - stack.getDamageValue();
        int threshold = tweak.getInt("threshold", 5);
        return stack.nextDamageWillBreak() || remaining <= threshold;
    }

    /**
     * Per-client-tick hook: shows the low durability warning when the held item enters the danger zone.
     */
    public static void onClientTick(Minecraft client) {
        Tweak tweak = TweakRegistry.SAFETY_THRESHOLD;
        if (tweak == null || !tweak.isEnabled() || !tweak.getBool("notify_warning", true)) {
            inDangerZone = false;
            return;
        }

        LocalPlayer player = client.player;
        Level level = client.level;
        if (player == null || level == null || player.getAbilities().instabuild || player.isSpectator()) {
            inDangerZone = false;
            return;
        }

        boolean nowDanger = isProtected(player.getMainHandItem(), tweak);
        if (nowDanger && !inDangerZone) {
            client.gui.hud.setOverlayMessage(lowDurabilityMessage(player.getMainHandItem()), true);
        }
        inDangerZone = nowDanger;
    }

    private static void notifyProtected(Minecraft mc, LocalPlayer player, ItemStack stack, Tweak tweak) {
        long now = System.currentTimeMillis();
        if (now - lastWarningMs < WARNING_COOLDOWN_MS) {
            return;
        }
        lastWarningMs = now;

        if (tweak.getBool("notify_warning", true)) {
            mc.gui.hud.setOverlayMessage(lowDurabilityMessage(stack), false);
        }

        if (tweak.getBool("notify_sound", true)) {
            player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.7f, 0.5f);
        }
    }

    private static Component lowDurabilityMessage(ItemStack stack) {
        return Component.translatable(
                "message.world_tweaks.safety_threshold.low",
                stack.getHoverName()
        ).withColor(TextColor.RED);
    }

    private static boolean isInteractiveBlock(Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) != null) {
            return true;
        }
        BlockState state = level.getBlockState(pos);
        return state.is(BlockTags.DOORS)
                || state.is(BlockTags.TRAPDOORS)
                || state.is(BlockTags.FENCE_GATES)
                || state.is(BlockTags.BUTTONS)
                || state.is(BlockTags.BEDS)
                || state.is(BlockTags.ANVIL)
                || state.is(Blocks.CRAFTING_TABLE)
                || state.is(Blocks.LEVER)
                || state.is(Blocks.GRINDSTONE)
                || state.is(Blocks.LOOM)
                || state.is(Blocks.CARTOGRAPHY_TABLE)
                || state.is(Blocks.SMITHING_TABLE)
                || state.is(Blocks.STONECUTTER)
                || state.is(Blocks.NOTE_BLOCK)
                || state.is(Blocks.REPEATER)
                || state.is(Blocks.COMPARATOR)
                || state.is(Blocks.BELL);
    }
}
