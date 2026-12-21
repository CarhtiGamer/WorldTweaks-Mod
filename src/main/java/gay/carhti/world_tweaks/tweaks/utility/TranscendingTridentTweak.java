package gay.carhti.world_tweaks.tweaks.utility;

import gay.carhti.world_tweaks.core.WorldTweaksCore;
import gay.carhti.world_tweaks.utils.Tweak;
import gay.carhti.world_tweaks.utils.TweakRegistry;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Transcending Trident tweak – allows Riptide on tridents to work outside
 * of water/rain, governed by configurable options:
 *   • ground_check (true = block midair, false = allow midair)
 *   • require_water_bucket (true = require water bucket in either hand)
 *   • riptide_power (1.0-20.0, default 1.0)
 */
public final class TranscendingTridentTweak {

    private TranscendingTridentTweak() {}

    /**
     * Whether the "require water bucket" option is in effect.
     * Falls back to the default (true) when the tweak is disabled.
     */
    public static boolean requireWaterBucket() {
        Tweak tweak = TweakRegistry.TRANSCENDING_TRIDENT;
        return tweak == null || !tweak.isEnabled() || tweak.getBool("require_water_bucket", true);
    }

    /**
     * Checks if player holds a "riptide item" (water bucket) in either hand.
     * This is used to determine if dry-land Riptide is allowed.
     * Respects the "require_water_bucket" setting.
     */
    public static boolean isHoldingRiptideItem(Player player) {
        return isRiptideItem(player.getMainHandItem()) || isRiptideItem(player.getOffhandItem());
    }

    /**
     * Checks if an ItemStack is a "riptide item" (water bucket).
     * This does NOT depend on the "require_water_bucket" setting.
     * The setting controls whether this item is REQUIRED for dry-land Riptide.
     */
    public static boolean isRiptideItem(ItemStack itemStack) {
        if (itemStack.isEmpty()) {
            return false;
        }
        // Only water bucket enables dry-land Riptide
        return itemStack.is(Items.WATER_BUCKET);
    }

    /** True when the stack is a Riptide trident with a spin-attack strength greater than zero. */
    public static boolean isRiptideTrident(ItemStack itemStack, LivingEntity livingEntity) {
        if (!WorldTweaksCore.isIntegratedServerRunning()) {
            return false;
        }
        return EnchantmentHelper.getTridentSpinAttackStrength(itemStack, livingEntity) > 0;
    }

    /** Whether Riptide may fire at the player's current height, per the "ground_check" option. */
    public static boolean canUseRiptideAtCurrentHeight(Player player) {
        Tweak tweak = TweakRegistry.TRANSCENDING_TRIDENT;
        if (tweak != null && tweak.isEnabled() && !tweak.getBool("ground_check", true)) {
            return true; // allow mid-air
        }
        return player.onGround();
    }

    /** Applies the configured extra Riptide launch power on top of the vanilla push. */
    public static void boostRiptideLaunch(Player player, ItemStack tridentStack) {
        float riptideStrength = EnchantmentHelper.getTridentSpinAttackStrength(tridentStack, player);
        if (riptideStrength <= 0) {
            return;
        }

        // Use the riptide_power modifier (default 1.0 when disabled)
        Tweak tweak = TweakRegistry.TRANSCENDING_TRIDENT;
        double powerModifier = (tweak != null && tweak.isEnabled())
                ? tweak.getDouble("riptide_power", 1.0)
                : 1.0;
        double extraPowerModifier = powerModifier - 1.0;
        
        if (extraPowerModifier > 0) {
            Vec3 extraPush = player.getLookAngle().scale(riptideStrength * extraPowerModifier);
            player.push(extraPush.x, extraPush.y, extraPush.z);
        }
    }

    /** Pushes the player's inventory to other clients after a water-bucket use was blocked. */
    public static void resyncInventory(Player player) {
        if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
            serverPlayer.containerMenu.sendAllDataToRemote();
        }
    }

    /**
     * UseItemCallback handler to prevent accidental water bucket placement
     * when using a Riptide trident.
     */
    public static InteractionResult onItemUse(Player player, Level level, InteractionHand hand) {
        // Check if tweak is enabled
        Tweak tweak = TweakRegistry.TRANSCENDING_TRIDENT;
        if (tweak == null || !tweak.isEnabled() || !WorldTweaksCore.isIntegratedServerRunning()) {
            return InteractionResult.PASS;
        }

        ItemStack mainhand = player.getItemInHand(InteractionHand.MAIN_HAND);
        ItemStack offhand = player.getItemInHand(InteractionHand.OFF_HAND);

        // Check if player is holding a Riptide trident
        boolean hasRiptideMain = mainhand.getItem() == Items.TRIDENT 
                && EnchantmentHelper.getTridentSpinAttackStrength(mainhand, player) > 0;
        boolean hasRiptideOff = offhand.getItem() == Items.TRIDENT 
                && EnchantmentHelper.getTridentSpinAttackStrength(offhand, player) > 0;

        if (!hasRiptideMain && !hasRiptideOff) {
            return InteractionResult.PASS;
        }

        // Check if the hand being used has a riptide item (water bucket)
        // If so, prevent the use to avoid accidental water placement
        if (isRiptideItem(mainhand)) {
            if (hand.equals(InteractionHand.MAIN_HAND)) {
                resyncInventory(player);
                return InteractionResult.FAIL;
            }
        } else if (isRiptideItem(offhand)) {
            if (hand.equals(InteractionHand.OFF_HAND)) {
                resyncInventory(player);
                return InteractionResult.FAIL;
            }
        }

        return InteractionResult.PASS;
    }
}