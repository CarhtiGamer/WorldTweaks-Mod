package gay.carhti.world_tweaks.tweaks.utility;

import gay.carhti.world_tweaks.core.WorldTweaksCore;
import gay.carhti.world_tweaks.utils.Tweak;
import gay.carhti.world_tweaks.utils.TweakRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;

/**
 * Mace Attack: on a melee attack, temporarily swaps to the best Mace in the hotbar so the
 * hit lands with the Mace's smash and enchantments, then swaps back a couple of ticks later.
 * Relies on the MC-28289 same-tick attribute window.
 */
public final class MaceAttackTweak {
    public static final int NO_SWAP = -1;

    // Tracks the slot we're swapping from (for swap-back)
    private static int swapFromSlot = NO_SWAP;

    // Pending swap-back state for 2-tick delay
    private static int pendingSwapBackSlot = NO_SWAP;
    private static int swapBackDelayTicks = 0;

    // Cached enchantment holders - initialized once
    private static Holder<Enchantment> DENSITY_HOLDER;
    private static Holder<Enchantment> BREACH_HOLDER;
    private static boolean holdersInitialized = false;

    // Tick counter to prevent duplicate swaps within the same game tick
    private static int lastSwapTick = -1;

    private MaceAttackTweak() {}

    private static int antiDesyncGuardTick(Minecraft mc) {
        if (mc.level == null) return -1;
        int currentTick = (int) mc.level.getGameTime();
        if (currentTick == lastSwapTick) {
            return -1; // Prevent duplicate swap within same tick
        }
        lastSwapTick = currentTick;
        return currentTick;
    }

    /**
     * Called on client tick to handle delayed swap-back.
     */
    public static void onClientTick(Minecraft mc) {
        if (mc.player == null || pendingSwapBackSlot == NO_SWAP) {
            return;
        }

        // 2-tick delay: swap back after 2 ticks
        if (swapBackDelayTicks > 0) {
            swapBackDelayTicks--;
        } else {
            mc.player.getInventory().setSelectedSlot(pendingSwapBackSlot);
            pendingSwapBackSlot = NO_SWAP;
            swapBackDelayTicks = 0;
        }
    }

    /**
     * Called before attack - performs the attribute swap on the same tick.
     * MC-28289 exploit: Hold sword/axe -> swap to mace on same tick -> attack uses
     * sword's base attributes (damage, speed, reach) + mace's smash/enchantments.
     */
    public static int beforeAttack(Player player, Entity target) {
        Tweak tweak = TweakRegistry.MACE_ATTACK;
        if (tweak == null || !tweak.isEnabled() || !WorldTweaksCore.isIntegratedServerRunning()) {
            return NO_SWAP;
        }

        Minecraft mc = Minecraft.getInstance();
        if (player == null || player != mc.player || player.isSpectator()) {
            return NO_SWAP;
        }

        if (!(target instanceof LivingEntity)) {
            return NO_SWAP;
        }

        // Check fall distance requirement
        boolean isFalling = player.fallDistance >= tweak.getDouble("fall_distance", 1.5)
                && !player.onGround() && !player.isFallFlying();

        // Determine enchantment preference (resolve AUTO)
        TweakRegistry.MaceEnchantmentPreference pref =
                tweak.getEnum("enchant_preference", TweakRegistry.MaceEnchantmentPreference.AUTO);
        if (pref == TweakRegistry.MaceEnchantmentPreference.AUTO) {
            pref = isFalling ? TweakRegistry.MaceEnchantmentPreference.DENSITY : TweakRegistry.MaceEnchantmentPreference.BREACH;
        }

        // Trigger only when currently holding an allowed weapon type (sword/axe)
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty() || !isAllowedItem(tweak, held)) {
            return NO_SWAP;
        }

        Inventory inventory = player.getInventory();
        int currentSlot = inventory.getSelectedSlot();

        // Find mace in hotbar only (per requirement)
        int foundMaceSlot = findBestMaceSlot(mc, inventory, pref, isFalling);
        if (foundMaceSlot == NO_SWAP || foundMaceSlot == currentSlot) {
            return NO_SWAP;
        }

        // Anti-desync guard
        if (antiDesyncGuardTick(mc) < 0) {
            return NO_SWAP;
        }

        // Save the original slot for swap-back
        swapFromSlot = currentSlot;

        // Direct hotbar swap (same tick - this is the MC-28289 exploit window)
        int hotbarSize = Inventory.getSelectionSize();
        if (foundMaceSlot < hotbarSize) {
            inventory.setSelectedSlot(foundMaceSlot);
            return currentSlot;
        }

        return NO_SWAP; // Mace not in hotbar, no swap
    }

    /**
     * Checks if held item is an allowed weapon type (sword/axe) per config.
     */
    private static boolean isAllowedItem(Tweak tweak, ItemStack stack) {
        boolean allowSword = tweak.getBool("sword", true);
        boolean allowAxe = tweak.getBool("axe", true);
        if (!allowSword && !allowAxe) {
            return true;
        }
        if (allowSword && stack.is(ItemTags.SWORDS)) return true;
        return allowAxe && stack.is(ItemTags.AXES);
    }

    /**
     * Called after attack - schedules the original slot restoration with 2-tick delay.
     */
    public static void afterAttack(Player player, int previousSlot, Runnable syncCarriedItem) {
        if (previousSlot == NO_SWAP || player == null || swapFromSlot == NO_SWAP) {
            return;
        }

        Tweak tweak = TweakRegistry.MACE_ATTACK;
        // Use live config for swap_back
        if (tweak != null && tweak.isEnabled() && tweak.getBool("swap_back", true)) {
            // Schedule swap-back for 2 ticks later
            pendingSwapBackSlot = previousSlot;
            swapBackDelayTicks = 2;
            if (syncCarriedItem != null) {
                syncCarriedItem.run();
            }
        }
        swapFromSlot = NO_SWAP;
    }

    /**
     * Called when attack is canceled (e.g. by SafetyThresholdTweak).
     * Always restores the previous slot immediately.
     */
    public static void cancelSwap(Player player, int previousSlot) {
        if (previousSlot == NO_SWAP || player == null || swapFromSlot == NO_SWAP) {
            return;
        }
        player.getInventory().setSelectedSlot(previousSlot);
        swapFromSlot = NO_SWAP;
    }

    /**
     * Ensures enchantment holders are initialized. Called once on first use.
     */
    private static void ensureHoldersInitialized(Minecraft mc) {
        if (holdersInitialized) return;
        if (mc.level == null) return;
        var registry = mc.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        DENSITY_HOLDER = registry.getOrThrow(Enchantments.DENSITY);
        BREACH_HOLDER = registry.getOrThrow(Enchantments.BREACH);
        holdersInitialized = true;
    }

    /**
     * Single-pass search for best mace slot using tier + enchantment-level scoring.
     * A mace that does not match the preference has tier 0 and is never swapped to, so AUTO
     * while not falling requires a Breach mace in the hotbar.
     * Tiers: DENSITY (3) > BREACH (2) > any mace while falling (1); NONE matches any mace (1).
     * Within the same tier, the mace with the higher level of the preferred enchantment wins.
     */
    private static int findBestMaceSlot(Minecraft mc, Inventory inventory, TweakRegistry.MaceEnchantmentPreference pref, boolean isFalling) {
        ensureHoldersInitialized(mc);
        int hotbarSize = Inventory.getSelectionSize();

        int bestSlot = NO_SWAP;
        int bestTier = 0; // 0 = mace without the preferred enchantment: no swap at all
        int bestLevel = 0;

        for (int slot = 0; slot < hotbarSize; slot++) {
            ItemStack stack = inventory.getItem(slot);
            // Direct item reference comparison is faster than stack.is(Items.MACE)
            if (stack.getItem() != Items.MACE) continue;

            int densityLevel = EnchantmentHelper.getItemEnchantmentLevel(DENSITY_HOLDER, stack);
            int breachLevel = EnchantmentHelper.getItemEnchantmentLevel(BREACH_HOLDER, stack);

            int tier = 0;
            int level = 0;
            switch (pref) {
                case NONE -> tier = 1;
                case DENSITY -> {
                    if (densityLevel > 0) {
                        tier = 3;
                        level = densityLevel;
                    } else if (isFalling) {
                        tier = 1; // fallback only when falling
                    }
                }
                case BREACH -> {
                    if (breachLevel > 0) {
                        tier = 2;
                        level = breachLevel;
                    }
                }
            }

            if (tier > bestTier || (tier == bestTier && level > bestLevel)) {
                bestTier = tier;
                bestLevel = level;
                bestSlot = slot;
            }
        }
        return bestSlot;
    }
}