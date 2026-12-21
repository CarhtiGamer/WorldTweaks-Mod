package gay.carhti.world_tweaks.tweaks.utility;

import gay.carhti.world_tweaks.core.WorldTweaksCore;
import gay.carhti.world_tweaks.utils.Tweak;
import gay.carhti.world_tweaks.utils.TweakRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Elytra Hot-Swap: using a Firework Rocket auto-equips an Elytra (swapping out a chestplate)
 * to start a glider takeoff, then restores the chestplate on landing.
 */
public final class ElytraHotSwapTweak {
    private static final int CHEST_MENU_SLOT = 6;
    private static final int NO_SLOT = -1;
    private static final int TAKEOFF_TIMEOUT_TICKS = 10;

    private enum TakeoffPhase {
        IDLE,
        WAIT_AIRBORNE
    }

    private static TakeoffPhase phase = TakeoffPhase.IDLE;
    private static InteractionHand activeHand = InteractionHand.MAIN_HAND;
    private static int phaseTicks = 0;
    private static boolean firingBoostRocket = false;

    private static boolean swappedInElytra = false;
    private static boolean hadChestplateBefore = false;
    private static int savedInventorySlot = NO_SLOT;
    private static int flightGraceTicks = 0;

    private ElytraHotSwapTweak() {}

    /**
     * Hook for MultiPlayerGameMode#useItem (right-clicking air with a Firework Rocket).
     *
     * @return true if Elytra takeoff consumed this right-click.
     */
    public static boolean onUseItem(Player player, InteractionHand hand) {
        if (firingBoostRocket) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (player == null || player != mc.player) {
            return false;
        }
        return tryBeginTakeoff(mc, (LocalPlayer) player, hand);
    }

    /**
     * Hook for MultiPlayerGameMode#useItemOn (right-clicking a block with a Firework Rocket).
     * Keep Elytra takeoff low priority: it only fires when the player is not looking at a block
     * (i.e. sneaking, which signals intentional override of normal block interaction).
     *
     * @return true if Elytra takeoff consumed this right-click.
     */
    public static boolean onUseItemOn(LocalPlayer player, InteractionHand hand, BlockHitResult hitResult) {
        if (firingBoostRocket) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (player == null || player != mc.player || mc.level == null) {
            return false;
        }

        if (hitResult != null && !player.isSecondaryUseActive()) {
            return false;
        }

        return tryBeginTakeoff(mc, player, hand);
    }

    public static void onClientTick(Minecraft client) {
        LocalPlayer player = client.player;
        MultiPlayerGameMode gameMode = client.gameMode;
        ClientPacketListener connection = client.getConnection();

        if (player == null || gameMode == null || connection == null || client.level == null) {
            resetState();
            return;
        }

        Tweak tweak = TweakRegistry.ELYTRA_HOT_SWAP;
        if (tweak == null || !tweak.isEnabled()) {
            resetState();
            return;
        }

        // 1. Advance active takeoff sequence (works from ground, air, water, or lava)
        if (phase == TakeoffPhase.WAIT_AIRBORNE) {
            handleTakeoffTick(player, gameMode, connection, tweak);
            return;
        }

        // 2. Restore chestplate on landing if the mod equipped the Elytra
        if (swappedInElytra) {
            if (player.isFallFlying()) {
                flightGraceTicks = 0;
            } else if (flightGraceTicks > 0) {
                flightGraceTicks--;
            } else if (player.onGround() || player.isInWater() || player.isInLava()) {
                if (tweak.getBool("restore_on_land", true)) {
                    tryRestoreChestplate(player, gameMode);
                }
                clearSwapTracking();
            }
        }
    }

    private static boolean tryBeginTakeoff(Minecraft mc, LocalPlayer player, InteractionHand hand) {
        Tweak tweak = TweakRegistry.ELYTRA_HOT_SWAP;
        MultiPlayerGameMode gameMode = mc.gameMode;
        if (!WorldTweaksCore.isIntegratedServerRunning()
                || tweak == null || !tweak.isEnabled() || gameMode == null || mc.level == null) {
            return false;
        }

        ItemStack usedStack = player.getItemInHand(hand);
        if (!usedStack.is(Items.FIREWORK_ROCKET)) {
            return false;
        }

        // Consume duplicate clicks while a takeoff jump is already in progress
        if (phase != TakeoffPhase.IDLE) {
            return true;
        }

        if (mc.gui.screen() != null || !canStartTakeoff(player)) {
            return false;
        }

        // Equip Elytra ONLY if not currently wearing a usable one
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (!isUsableGlider(chest)) {
            if (!canManipulateInventory(player)) {
                return false;
            }
            if (!chest.isEmpty() && EnchantmentHelper.has(chest, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE)) {
                return false;
            }

            Inventory inv = player.getInventory();
            int elytraSlot = findBestElytraSlot(inv);
            if (elytraSlot == NO_SLOT) {
                return false;
            }

            boolean wearingChestplate = isChestplate(chest);
            swapInventoryWithChest(player, gameMode, elytraSlot);

            swappedInElytra = true;
            hadChestplateBefore = wearingChestplate;
            savedInventorySlot = elytraSlot;
        }

        // Step 1: launch upward when grounded (no-op otherwise, e.g. in water/lava/air)
        if (player.onGround()) {
            player.jumpFromGround();
        }
        activeHand = hand;
        phase = TakeoffPhase.WAIT_AIRBORNE;
        phaseTicks = 0;
        flightGraceTicks = 0;
        return true;
    }

    private static void handleTakeoffTick(LocalPlayer player, MultiPlayerGameMode gameMode,
                                          ClientPacketListener connection, Tweak tweak) {
        phaseTicks++;

        if (player.onClimbable() || player.isPassenger() || player.isSpectator() || player.getAbilities().mayfly) {
            abortTakeoff(player, gameMode, tweak);
            return;
        }

        if (!isUsableGlider(player.getItemBySlot(EquipmentSlot.CHEST))) {
            abortTakeoff(player, gameMode, tweak);
            return;
        }

        // Engage fall flying (works from ground, air, water, or lava)
        if (!player.isFallFlying()) {
            if (player.tryToStartFallFlying()) {
                connection.send(new ServerboundPlayerCommandPacket(
                        player, ServerboundPlayerCommandPacket.Action.START_FALL_FLYING
                ));
            } else {
                if (phaseTicks >= TAKEOFF_TIMEOUT_TICKS) {
                    abortTakeoff(player, gameMode, tweak);
                }
                return;
            }
        }

        // Fire the firework rocket to boost into flight
        if (player.isFallFlying() && player.getItemInHand(activeHand).is(Items.FIREWORK_ROCKET)) {
            firingBoostRocket = true;
            try {
                gameMode.useItem(player, activeHand);
            } finally {
                firingBoostRocket = false;
            }
        }

        phase = TakeoffPhase.IDLE;
        phaseTicks = 0;
        flightGraceTicks = 6;
    }

    private static void abortTakeoff(LocalPlayer player, MultiPlayerGameMode gameMode, Tweak tweak) {
        phase = TakeoffPhase.IDLE;
        phaseTicks = 0;
        if (swappedInElytra) {
            if (tweak.getBool("restore_on_land", true)) {
                tryRestoreChestplate(player, gameMode);
            }
            clearSwapTracking();
        }
    }

    private static boolean canStartTakeoff(LocalPlayer player) {
        return !player.onClimbable()
                && !player.isPassenger()
                && !player.isSpectator()
                && !player.getAbilities().mayfly
                && !player.isFallFlying();
    }

    private static boolean canManipulateInventory(LocalPlayer player) {
        return player.containerMenu == player.inventoryMenu
                && player.inventoryMenu.getCarried().isEmpty();
    }

    private static void tryRestoreChestplate(LocalPlayer player, MultiPlayerGameMode gameMode) {
        if (!canManipulateInventory(player)) {
            return;
        }

        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (!isGlider(chest)) {
            return;
        }
        if (EnchantmentHelper.has(chest, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE)) {
            return;
        }

        Inventory inv = player.getInventory();
        int targetSlot;

        if (hadChestplateBefore) {
            if (isValidInventorySlot(savedInventorySlot) && isChestplate(inv.getItem(savedInventorySlot))) {
                targetSlot = savedInventorySlot;
            } else {
                targetSlot = findBestChestplateSlot(inv);
            }
        } else {
            if (isValidInventorySlot(savedInventorySlot) && inv.getItem(savedInventorySlot).isEmpty()) {
                targetSlot = savedInventorySlot;
            } else {
                targetSlot = findFirstEmptySlot(inv);
            }
        }

        if (targetSlot != NO_SLOT) {
            swapInventoryWithChest(player, gameMode, targetSlot);
        }
    }

    /**
     * Swaps an Inventory index (0-8 hotbar, 9-35 main inventory) with the chest armor slot (menu index 6).
     */
    private static void swapInventoryWithChest(LocalPlayer player, MultiPlayerGameMode gameMode, int invIndex) {
        int containerId = player.inventoryMenu.containerId;

        if (invIndex < Inventory.getSelectionSize()) {
            gameMode.handleContainerInput(containerId, CHEST_MENU_SLOT, invIndex, ContainerInput.SWAP, player);
            return;
        }

        ItemStack slotStack = player.getInventory().getItem(invIndex);
        if (slotStack.isEmpty()) {
            gameMode.handleContainerInput(containerId, CHEST_MENU_SLOT, 0, ContainerInput.PICKUP, player);
            gameMode.handleContainerInput(containerId, invIndex, 0, ContainerInput.PICKUP, player);
        } else {
            gameMode.handleContainerInput(containerId, invIndex, 0, ContainerInput.PICKUP, player);
            gameMode.handleContainerInput(containerId, CHEST_MENU_SLOT, 0, ContainerInput.PICKUP, player);
            if (!player.inventoryMenu.getCarried().isEmpty()) {
                gameMode.handleContainerInput(containerId, invIndex, 0, ContainerInput.PICKUP, player);
            }
        }
    }

    private static int findBestElytraSlot(Inventory inv) {
        int bestSlot = NO_SLOT;
        int bestScore = Integer.MIN_VALUE;

        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            ItemStack stack = inv.getItem(i);
            if (!isUsableGlider(stack)) continue;

            int remaining = stack.isDamageableItem() ? (stack.getMaxDamage() - stack.getDamageValue()) : 1000;
            int score = remaining + (stack.isEnchanted() ? 5000 : 0);
            if (score > bestScore) {
                bestScore = score;
                bestSlot = i;
            }
        }
        return bestSlot;
    }

    private static int findBestChestplateSlot(Inventory inv) {
        int bestSlot = NO_SLOT;
        int bestScore = Integer.MIN_VALUE;

        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            ItemStack stack = inv.getItem(i);
            if (!isChestplate(stack)) continue;

            int remaining = stack.isDamageableItem() ? (stack.getMaxDamage() - stack.getDamageValue()) : 1000;
            int score = remaining + (stack.isEnchanted() ? 5000 : 0);
            if (score > bestScore) {
                bestScore = score;
                bestSlot = i;
            }
        }
        return bestSlot;
    }

    private static int findFirstEmptySlot(Inventory inv) {
        for (int i = Inventory.getSelectionSize(); i < Inventory.INVENTORY_SIZE; i++) {
            if (inv.getItem(i).isEmpty()) return i;
        }
        for (int i = 0; i < Inventory.getSelectionSize(); i++) {
            if (inv.getItem(i).isEmpty()) return i;
        }
        return NO_SLOT;
    }

    private static boolean isGlider(ItemStack stack) {
        return !stack.isEmpty() && stack.has(DataComponents.GLIDER);
    }

    private static boolean isUsableGlider(ItemStack stack) {
        return isGlider(stack) && !stack.nextDamageWillBreak();
    }

    private static boolean isChestplate(ItemStack stack) {
        if (stack.isEmpty() || stack.has(DataComponents.GLIDER)) {
            return false;
        }
        Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
        return equippable != null && equippable.slot() == EquipmentSlot.CHEST;
    }

    private static boolean isValidInventorySlot(int slot) {
        return slot >= 0 && slot < Inventory.INVENTORY_SIZE;
    }

    private static void clearSwapTracking() {
        swappedInElytra = false;
        hadChestplateBefore = false;
        savedInventorySlot = NO_SLOT;
        flightGraceTicks = 0;
    }

    private static void resetState() {
        phase = TakeoffPhase.IDLE;
        activeHand = InteractionHand.MAIN_HAND;
        phaseTicks = 0;
        firingBoostRocket = false;
        clearSwapTracking();
    }
}