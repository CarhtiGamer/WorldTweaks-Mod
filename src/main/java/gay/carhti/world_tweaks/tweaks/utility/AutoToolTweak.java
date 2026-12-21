package gay.carhti.world_tweaks.tweaks.utility;

import gay.carhti.world_tweaks.core.WorldTweaksCore;
import gay.carhti.world_tweaks.utils.Tweak;
import gay.carhti.world_tweaks.utils.TweakRegistry;
import gay.carhti.world_tweaks.utils.TweakRegistry.AutoToolEnchantPref;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StainedGlassPaneBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Optional;

/**
 * Auto Tool: while mining, automatically switches to the best tool for the targeted block
 * (harvest chance, speed, enchantments, durability) and can switch back when mining stops.
 */
public final class AutoToolTweak {
    private static final int NO_SLOT = -1;
    private static final float SPEED_EPSILON = 0.01f;

    private static boolean miningSessionActive = false;
    private static long lastEvaluatedPosLong = Long.MIN_VALUE;
    private static BlockState lastEvaluatedState = null;
    private static int lastManagedSlot = NO_SLOT;
    private static int savedOriginalSlot = NO_SLOT;
    private static int swappedFromInventorySlot = NO_SLOT;
    private static int swappedToHotbarSlot = NO_SLOT;

    // Block-classification cache: keyed by (Level, BlockState). Vanilla/data-pack BlockState
    // instances are interned and are rebuilt on /reload or dimension change, so reusing them
    // here is safe and forces a recompute whenever the world or registries change.
    private static Level cachedClassLevel = null;
    private static BlockState cachedClassState = null;
    private static boolean cachedShearDrop = false;
    private static boolean cachedFragile = false;
    private static boolean cachedOre = false;
    private AutoToolTweak() {}

    public static void onStartMining(BlockPos pos, Runnable syncCarriedItem) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        Tweak tweak = TweakRegistry.AUTO_TOOL;
        if (tweak == null || !tweak.isEnabled() || !WorldTweaksCore.isIntegratedServerRunning()
                || (tweak.getBool("must_sneaking", false) && !player.isShiftKeyDown())) {
            return;
        }
        beginMiningSession(player.getInventory().getSelectedSlot());
        evaluateAndSwitch(mc, pos, syncCarriedItem);
    }

    public static void onContinueMining(BlockPos pos, Runnable syncCarriedItem) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        Tweak tweak = TweakRegistry.AUTO_TOOL;
        if (tweak == null || !tweak.isEnabled() || !WorldTweaksCore.isIntegratedServerRunning()
                || (tweak.getBool("must_sneaking", false) && !player.isShiftKeyDown())) {
            return;
        }
        if (!miningSessionActive) {
            beginMiningSession(player.getInventory().getSelectedSlot());
        }
        evaluateAndSwitch(mc, pos, syncCarriedItem);
    }

    public static void onStopMining() {
        Minecraft mc = Minecraft.getInstance();
        Tweak tweak = TweakRegistry.AUTO_TOOL;
        boolean switchBack = WorldTweaksCore.isIntegratedServerRunning()
                && tweak != null && tweak.isEnabled() && tweak.getBool("swap_back", true);
        endMiningSession(mc.player, mc.gameMode, switchBack);
    }

    public static void onClientTick(Minecraft client) {
        LocalPlayer player = client.player;
        MultiPlayerGameMode gameMode = client.gameMode;
        Tweak tweak = TweakRegistry.AUTO_TOOL;

        if (player == null || gameMode == null || client.level == null) {
            resetAll();
            return;
        }

        if (tweak == null || !tweak.isEnabled()) {
            if (miningSessionActive) {
                resetAll();
            }
            return;
        }

        if (!miningSessionActive) {
            return;
        }

        if (!gameMode.isDestroying() && !client.options.keyAttack.isDown()) {
            boolean switchBack = tweak.getBool("swap_back", true);
            endMiningSession(player, gameMode, switchBack);
        }
    }

    private static void evaluateAndSwitch(Minecraft mc, BlockPos pos, Runnable syncCarriedItem) {
        Tweak tweak = TweakRegistry.AUTO_TOOL;
        LocalPlayer player = mc.player;
        Level level = mc.level;
        MultiPlayerGameMode gameMode = mc.gameMode;

        if (tweak == null || !tweak.isEnabled() || player == null || level == null || gameMode == null) {
            return;
        }

        Inventory inv = player.getInventory();
        BlockState state = level.getBlockState(pos);
        int currentSlot = inv.getSelectedSlot();
        if (isAlreadyEvaluated(pos, state, currentSlot)) {
            return;
        }

        int targetSlot = selectBestSlot(tweak, level, player, pos, state);
        if (targetSlot != NO_SLOT) {
            boolean trackSwitchBack = tweak.getBool("swap_back", true);
            if (switchToSlot(player, gameMode, targetSlot, trackSwitchBack)) {
                syncCarriedItem.run();
            }
        }

        markEvaluated(pos, state, inv.getSelectedSlot());
    }

    private static int selectBestSlot(Tweak tweak, Level level, Player player, BlockPos pos, BlockState state) {
        if (tweak == null || !tweak.isEnabled() || level == null || player == null || state == null) {
            return NO_SLOT;
        }
        if (player.getAbilities().instabuild || player.isSpectator() || state.isAir()) {
            return NO_SLOT;
        }
        float blockHardness = state.getDestroySpeed(level, pos);
        if (blockHardness < 0.0f) {
            return NO_SLOT;
        }
        boolean instantBreak = blockHardness == 0.0f;
        boolean requiresCorrectTool = state.requiresCorrectToolForDrops();

        boolean hotbarOnly = tweak.getBool("hotbar_only", false);
        boolean preserveDurability = tweak.getBool("preserve_durability", true);
        boolean durabilityCheck = tweak.getBool("durability_check", true);
        double minDurabilityPercent = tweak.getDouble("min_durability_percent", 2.5);
        AutoToolEnchantPref enchantPref = tweak.getEnum("enchant_preference", AutoToolEnchantPref.AUTO);

        boolean shearDropBlock, fragileBlock, oreBlock;
        if (level == cachedClassLevel && state == cachedClassState) {
            shearDropBlock = cachedShearDrop;
            fragileBlock = cachedFragile;
            oreBlock = cachedOre;
        } else {
            shearDropBlock = isShearDropBlock(state);
            fragileBlock = isFragileSilkTouchBlock(state);
            oreBlock = isOreBlock(state);
            cachedClassLevel = level;
            cachedClassState = state;
            cachedShearDrop = shearDropBlock;
            cachedFragile = fragileBlock;
            cachedOre = oreBlock;
        }
        if (instantBreak && !shearDropBlock && !fragileBlock
                && enchantPref != AutoToolEnchantPref.SILK_TOUCH
                && enchantPref != AutoToolEnchantPref.FORTUNE) {
            return NO_SLOT;
        }

        // Holders are resolved from the current level's live registry access (datapack-safe) and
        // only for the enchantments the configured preference can actually use.
        Holder<Enchantment> efficiencyHolder = null;
        Holder<Enchantment> silkTouchHolder = null;
        Holder<Enchantment> fortuneHolder = null;
        Optional<Registry<Enchantment>> enchantRegistry = level.registryAccess().lookup(Registries.ENCHANTMENT);
        if (enchantRegistry.isPresent()) {
            Registry<Enchantment> reg = enchantRegistry.get();
            efficiencyHolder = reg.get(Enchantments.EFFICIENCY).orElse(null);
            if (enchantPref == AutoToolEnchantPref.AUTO || enchantPref == AutoToolEnchantPref.SILK_TOUCH) {
                silkTouchHolder = reg.get(Enchantments.SILK_TOUCH).orElse(null);
            }
            if (enchantPref == AutoToolEnchantPref.AUTO || enchantPref == AutoToolEnchantPref.FORTUNE) {
                fortuneHolder = reg.get(Enchantments.FORTUNE).orElse(null);
            }
        }

        Inventory inv = player.getInventory();
        int currentSlot = inv.getSelectedSlot();
        int hotbarSize = Inventory.getSelectionSize();
        int searchLimit = hotbarOnly ? hotbarSize : Inventory.INVENTORY_SIZE;

        ItemStack currentStack = inv.getItem(currentSlot);
        boolean currentUsable = !isUnusable(currentStack);

        int bestSlot = NO_SLOT;
        boolean bestCanHarvest = false;
        boolean bestDurabilitySafe = false;
        boolean bestShearsMatch = false;
        int bestEnchantTier = -1;
        float bestEffectiveSpeed = -1.0f;
        boolean bestIsHotbar = false;

        for (int slot = 0; slot < searchLimit; slot++) {
            ItemStack stack = inv.getItem(slot);
            if (stack.isEmpty() || isUnusable(stack)) continue;
            boolean correctTool = stack.isCorrectToolForDrops(state);
            boolean canHarvest = !requiresCorrectTool || correctTool;
            float rawSpeed = stack.getDestroySpeed(state);
            float effectiveSpeed = computeEffectiveSpeed(stack, rawSpeed, canHarvest, efficiencyHolder);
            boolean durabilitySafe = !durabilityCheck || !isLowDurability(stack, minDurabilityPercent);
            boolean shearsMatch = isShears(stack) && (shearDropBlock || rawSpeed > 1.0f);
            int enchantTier = computeEnchantTier(stack, rawSpeed, canHarvest, instantBreak,
                    enchantPref, fragileBlock, oreBlock, silkTouchHolder, fortuneHolder);
            if (!(correctTool || rawSpeed > 1.0f || shearsMatch || enchantTier > 0)) continue;

            boolean isHotbar = slot < hotbarSize;
            if (bestSlot == NO_SLOT || isCandidateBetter(
                    canHarvest, durabilitySafe, shearsMatch, enchantTier, effectiveSpeed, isHotbar, slot == currentSlot, hotbarOnly,
                    bestCanHarvest, bestDurabilitySafe, bestShearsMatch, bestEnchantTier, bestEffectiveSpeed, bestIsHotbar, bestSlot == currentSlot)) {
                bestSlot = slot;
                bestCanHarvest = canHarvest;
                bestDurabilitySafe = durabilitySafe;
                bestShearsMatch = shearsMatch;
                bestEnchantTier = enchantTier;
                bestEffectiveSpeed = effectiveSpeed;
                bestIsHotbar = isHotbar;
            }
        }

        if (bestSlot == NO_SLOT && preserveDurability) {
            if (isUnusable(currentStack) || (durabilityCheck && isLowDurability(currentStack, minDurabilityPercent))) {
                int fallback = findNonDamageableHotbarSlot(inv);
                if (fallback != NO_SLOT && fallback != currentSlot) {
                    return fallback;
                }
            }
            return NO_SLOT;
        }
        if (bestSlot == NO_SLOT || bestSlot == currentSlot || !currentUsable) {
            return bestSlot == NO_SLOT || bestSlot == currentSlot ? NO_SLOT : bestSlot;
        }
        return bestSlot;
    }

    private static boolean isCandidateBetter(
            boolean aHarvest, boolean aSafe, boolean aShears, int aEnchant, float aSpeed, boolean aHotbar, boolean aIsCurrent, boolean hotbarOnly,
            boolean bHarvest, boolean bSafe, boolean bShears, int bEnchant, float bSpeed, boolean bHotbar, boolean bIsCurrent
    ) {
        if (aHarvest != bHarvest) return aHarvest;
        if (!hotbarOnly && aSafe != bSafe) return aSafe;
        if (aShears != bShears) return aShears;
        if (aEnchant != bEnchant) return aEnchant > bEnchant;
        if (Math.abs(aSpeed - bSpeed) > SPEED_EPSILON) return aSpeed > bSpeed;
        if (aIsCurrent != bIsCurrent) return aIsCurrent;
        if (aHotbar != bHotbar) return aHotbar;
        return false;
    }

    private static boolean isLowDurability(ItemStack stack, double minPercent) {
        if (stack.isEmpty() || !stack.isDamageableItem()) {
            return false;
        }
        int maxDamage = stack.getMaxDamage();
        if (maxDamage <= 0) {
            return false;
        }
        if (stack.nextDamageWillBreak()) {
            return true;
        }
        int remaining = maxDamage - stack.getDamageValue();
        return (remaining * 100.0) < (maxDamage * minPercent);
    }

    private static boolean isUnusable(ItemStack stack) {
        return !stack.isEmpty() && stack.isDamageableItem() && stack.getDamageValue() >= stack.getMaxDamage();
    }

    private static boolean isShears(ItemStack stack) {
        return !stack.isEmpty() && (stack.is(Items.SHEARS) || stack.getItem() instanceof ShearsItem);
    }

    private static float computeEffectiveSpeed(ItemStack stack, float rawSpeed, boolean canHarvest, Holder<Enchantment> effHolder) {
        float speed = rawSpeed;
        if (speed > 1.0f && !stack.isEmpty() && effHolder != null) {
            int eff = EnchantmentHelper.getItemEnchantmentLevel(effHolder, stack);
            if (eff > 0) {
                speed += (float) (eff * eff + 1);
            }
        }
        return canHarvest ? speed : (speed * 0.3f);
    }

    private static int computeEnchantTier(
            ItemStack stack, float rawSpeed, boolean canHarvest, boolean instantBreak,
            AutoToolEnchantPref pref, boolean fragileBlock, boolean oreBlock,
            Holder<Enchantment> silkHolder, Holder<Enchantment> fortuneHolder
    ) {
        if (stack.isEmpty() || pref == AutoToolEnchantPref.NONE || !canHarvest) {
            return 0;
        }
        boolean toolRelevant = rawSpeed > 1.0f || instantBreak || fragileBlock;
        if (!toolRelevant) {
            return 0;
        }
        int silk = (silkHolder != null) ? EnchantmentHelper.getItemEnchantmentLevel(silkHolder, stack) : 0;
        int fortune = (fortuneHolder != null) ? EnchantmentHelper.getItemEnchantmentLevel(fortuneHolder, stack) : 0;

        return switch (pref) {
            case AUTO -> {
                if (fragileBlock && silk > 0) yield 10;
                if (oreBlock && fortune > 0) yield 1 + fortune;
                yield 0;
            }
            case SILK_TOUCH -> silk > 0 ? 10 : 0;
            case FORTUNE -> fortune > 0 ? (1 + fortune) : 0;
            case NONE -> 0;
        };
    }

    private static boolean isShearDropBlock(BlockState state) {
        return state.is(BlockTags.LEAVES)
                || state.is(BlockTags.WOOL)
                || state.is(Blocks.COBWEB)
                || state.is(Blocks.VINE)
                || state.is(Blocks.GLOW_LICHEN)
                || state.is(Blocks.SHORT_GRASS)
                || state.is(Blocks.TALL_GRASS)
                || state.is(Blocks.FERN)
                || state.is(Blocks.LARGE_FERN)
                || state.is(Blocks.DEAD_BUSH)
                || state.is(Blocks.SEAGRASS)
                || state.is(Blocks.TALL_SEAGRASS)
                || state.is(Blocks.HANGING_ROOTS)
                || state.is(Blocks.TWISTING_VINES)
                || state.is(Blocks.WEEPING_VINES)
                || state.is(Blocks.NETHER_SPROUTS);
    }

    private static boolean isFragileSilkTouchBlock(BlockState state) {
        if (state.is(BlockTags.IMPERMEABLE)
                || state.is(BlockTags.ICE)
                || state.is(Blocks.GLASS_PANE)
                || state.getBlock() instanceof StainedGlassPaneBlock
                || state.is(Blocks.GLOWSTONE)
                || state.is(Blocks.SEA_LANTERN)
                || state.is(Blocks.ENDER_CHEST)
                || state.is(Blocks.BOOKSHELF)
                || state.is(Blocks.CHISELED_BOOKSHELF)
                || state.is(Blocks.MELON)
                || state.is(Blocks.BEE_NEST)
                || state.is(Blocks.BEEHIVE)
                || state.is(Blocks.TURTLE_EGG)
                || state.is(Blocks.BUDDING_AMETHYST)
                || state.is(Blocks.SCULK)
                || state.is(Blocks.SCULK_SENSOR)
                || state.is(Blocks.CALIBRATED_SCULK_SENSOR)
                || state.is(Blocks.SCULK_SHRIEKER)
                || state.is(Blocks.SCULK_CATALYST)) {
            return true;
        }
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return path.contains("glass") || path.endsWith("_ice");
    }

    private static boolean isOreBlock(BlockState state) {
        if (state.is(BlockTags.IRON_ORES)
                || state.is(BlockTags.COPPER_ORES)
                || state.is(BlockTags.GOLD_ORES)
                || state.is(Blocks.COAL_ORE)
                || state.is(Blocks.DEEPSLATE_COAL_ORE)
                || state.is(Blocks.REDSTONE_ORE)
                || state.is(Blocks.DEEPSLATE_REDSTONE_ORE)
                || state.is(Blocks.LAPIS_ORE)
                || state.is(Blocks.DEEPSLATE_LAPIS_ORE)
                || state.is(Blocks.DIAMOND_ORE)
                || state.is(Blocks.DEEPSLATE_DIAMOND_ORE)
                || state.is(Blocks.EMERALD_ORE)
                || state.is(Blocks.DEEPSLATE_EMERALD_ORE)
                || state.is(Blocks.NETHER_QUARTZ_ORE)
                || state.is(Blocks.NETHER_GOLD_ORE)
                || state.is(Blocks.GILDED_BLACKSTONE)
                || state.is(Blocks.AMETHYST_CLUSTER)) {
            return true;
        }
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return path.endsWith("_ore") || path.contains("_ore_");
    }

    // --- Hotbar & Session Management ---

    private static void beginMiningSession(int currentSlot) {
        if (!miningSessionActive) {
            miningSessionActive = true;
            lastManagedSlot = currentSlot;
            invalidateCache();
        }
    }

    private static boolean isAlreadyEvaluated(BlockPos pos, BlockState state, int currentSlot) {
        return lastEvaluatedState == state
                && lastEvaluatedPosLong == pos.asLong()
                && lastManagedSlot == currentSlot;
    }

    private static void markEvaluated(BlockPos pos, BlockState state, int activeSlot) {
        lastEvaluatedPosLong = pos.asLong();
        lastEvaluatedState = state;
        lastManagedSlot = activeSlot;
    }

    private static boolean switchToSlot(LocalPlayer player, MultiPlayerGameMode gameMode, int targetSlot, boolean trackForSwitchBack) {
        Inventory inv = player.getInventory();
        int currentSlot = inv.getSelectedSlot();
        int hotbarSize = Inventory.getSelectionSize();

        if (targetSlot < 0 || targetSlot >= Inventory.INVENTORY_SIZE || targetSlot == currentSlot) {
            return false;
        }

        if (trackForSwitchBack && savedOriginalSlot == NO_SLOT) {
            savedOriginalSlot = currentSlot;
        }

        if (targetSlot < hotbarSize) {
            inv.setSelectedSlot(targetSlot);
            lastManagedSlot = targetSlot;
            return true;
        }

        if (gameMode == null
                || player.containerMenu != player.inventoryMenu
                || !player.inventoryMenu.getCarried().isEmpty()) {
            return false;
        }

        int destHotbarSlot = findDestinationHotbarSlot(inv, currentSlot);
        gameMode.handleContainerInput(
                player.inventoryMenu.containerId,
                targetSlot,
                destHotbarSlot,
                ContainerInput.SWAP,
                player
        );

        if (trackForSwitchBack && swappedFromInventorySlot == NO_SLOT) {
            swappedFromInventorySlot = targetSlot;
            swappedToHotbarSlot = destHotbarSlot;
        }

        if (inv.getSelectedSlot() != destHotbarSlot) {
            inv.setSelectedSlot(destHotbarSlot);
        }
        lastManagedSlot = destHotbarSlot;
        return true;
    }

    private static void endMiningSession(LocalPlayer player, MultiPlayerGameMode gameMode, boolean switchBack) {
        if (!miningSessionActive) {
            return;
        }

        if (switchBack && player != null) {
            Inventory inv = player.getInventory();

            if (swappedFromInventorySlot != NO_SLOT
                    && swappedToHotbarSlot != NO_SLOT
                    && gameMode != null
                    && player.containerMenu == player.inventoryMenu
                    && player.inventoryMenu.getCarried().isEmpty()) {
                gameMode.handleContainerInput(
                        player.inventoryMenu.containerId,
                        swappedFromInventorySlot,
                        swappedToHotbarSlot,
                        ContainerInput.SWAP,
                        player
                );
            }

            if (savedOriginalSlot >= 0
                    && savedOriginalSlot < Inventory.getSelectionSize()
                    && inv.getSelectedSlot() != savedOriginalSlot) {
                inv.setSelectedSlot(savedOriginalSlot);
            }
        }

        resetAll();
    }

    private static void resetAll() {
        miningSessionActive = false;
        lastManagedSlot = NO_SLOT;
        invalidateCache();
        clearSwitchBackTracking();
    }

    private static int findDestinationHotbarSlot(Inventory inv, int currentSlot) {
        if (inv.getItem(currentSlot).isEmpty()) {
            return currentSlot;
        }
        int hotbarSize = Inventory.getSelectionSize();
        for (int slot = 0; slot < hotbarSize; slot++) {
            if (inv.getItem(slot).isEmpty()) {
                return slot;
            }
        }
        return currentSlot;
    }

    private static int findNonDamageableHotbarSlot(Inventory inv) {
        int hotbarSize = Inventory.getSelectionSize();
        for (int slot = 0; slot < hotbarSize; slot++) {
            if (inv.getItem(slot).isEmpty()) {
                return slot;
            }
        }
        for (int slot = 0; slot < hotbarSize; slot++) {
            ItemStack stack = inv.getItem(slot);
            if (!stack.isEmpty() && !stack.isDamageableItem()) {
                return slot;
            }
        }
        return NO_SLOT;
    }

    private static void invalidateCache() {
        lastEvaluatedPosLong = Long.MIN_VALUE;
        lastEvaluatedState = null;
    }

    private static void clearSwitchBackTracking() {
        savedOriginalSlot = NO_SLOT;
        swappedFromInventorySlot = NO_SLOT;
        swappedToHotbarSlot = NO_SLOT;
    }
}