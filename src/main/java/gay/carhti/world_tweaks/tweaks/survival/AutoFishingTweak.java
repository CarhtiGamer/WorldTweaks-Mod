package gay.carhti.world_tweaks.tweaks.survival;

import gay.carhti.world_tweaks.core.WorldTweaksCore;
import gay.carhti.world_tweaks.utils.Tweak;
import gay.carhti.world_tweaks.utils.TweakRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import static net.minecraft.world.level.material.Fluids.WATER;

/**
 * Auto-fishing: detects a fish bite on the player's own bobber and reels it in, then
 * optionally re-casts after a short delay. Bite detection uses the bobber splash sound
 * (primary) and a downward-dip check (fallback when the sound is delayed or muted).
 */
public final class AutoFishingTweak {
    private static final double SOUND_MAX_DIST_SQR = 2.25; // 1.5 blocks around player's bobber
    private static final int SETTLE_TICKS_FOR_MOTION = 20;
    private static final int SETTLE_TICKS_FOR_OPEN_WATER = 10;
    private static final int REEL_COOLDOWN_TICKS = 7; // ~350ms
    private static final int REEL_REMOVE_TIMEOUT_TICKS = 40; // ~2000ms

    private enum OpenWaterType {
        ABOVE_WATER,
        INSIDE_WATER,
        INVALID
    }

    private static int trackedHookId = -1;
    private static int hookInWaterTicks = 0;
    private static boolean checkedOpenWaterThisCast = false;

    // One-time open water warning tracker
    private static boolean warnedNotOpenWater = false;
    private static BlockPos lastWarnedPos = null;

    // Pending recast state after reeling in a catch
    private static boolean pendingRecast = false;
    private static int reeledHookId = -1;
    private static int recastTicksRemaining = 0;
    private static InteractionHand recastHand = InteractionHand.MAIN_HAND;
    private static int lastReelTicks = 0;
    private static int currentClientTicks = 0;

    private AutoFishingTweak() {}

    /**
     * Primary bite detection via FISHING_BOBBER_SPLASH sound packet near the player's own bobber.
     * Invoked on the main client thread at TAIL of ClientPacketListener#handleSoundEvent.
     */
    public static void onSoundPacket(ClientboundSoundPacket packet) {
        Tweak tweak = TweakRegistry.AUTO_FISHING;
        if (tweak == null || !tweak.isEnabled() || pendingRecast || !WorldTweaksCore.isIntegratedServerRunning()) {
            return;
        }

        if (packet.getSound().value() != SoundEvents.FISHING_BOBBER_SPLASH) {
            return;
        }

        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        MultiPlayerGameMode gameMode = client.gameMode;
        if (player == null || gameMode == null || client.level == null) {
            return;
        }

        FishingHook hook = player.fishing;
        if (hook == null || hook.isRemoved()) {
            return;
        }

        double dx = packet.getX() - hook.getX();
        double dy = packet.getY() - hook.getY();
        double dz = packet.getZ() - hook.getZ();
        if (dx * dx + dy * dy + dz * dz <= SOUND_MAX_DIST_SQR) {
            tryReelAndScheduleRecast(player, gameMode, tweak, hook);
        }
    }

    public static void onClientTick(Minecraft client) {
        LocalPlayer player = client.player;
        MultiPlayerGameMode gameMode = client.gameMode;
        Level level = client.level;

        if (player == null || gameMode == null || level == null) {
            resetState();
            return;
        }

        Tweak tweak = TweakRegistry.AUTO_FISHING;
        if (tweak == null || !tweak.isEnabled()) {
            resetState();
            return;
        }

        if (player.isSpectator()) {
            resetState();
            return;
        }

        currentClientTicks++;

        // 1. Handle scheduled recast after reeling in
        if (pendingRecast) {
            FishingHook currentHook = player.fishing;
            if (currentHook != null && !currentHook.isRemoved()) {
                if (currentHook.getId() == reeledHookId) {
                    if (currentClientTicks - lastReelTicks > REEL_REMOVE_TIMEOUT_TICKS) {
                        clearPendingRecast();
                    }
                    return;
                }
                clearPendingRecast();
            } else {
                ItemStack rod = player.getItemInHand(recastHand);
                if (!isUsableFishingRod(rod)) {
                    clearPendingRecast();
                    return;
                }
                if (recastTicksRemaining > 0) {
                    recastTicksRemaining--;
                } else {
                    InteractionHand handToCast = recastHand;
                    clearPendingRecast();
                    InteractionResult result = gameMode.useItem(player, handToCast);
                    if (result.consumesAction()) {
                        player.swing(handToCast, SwingAnimation.DEFAULT, true);
                    }
                }
                return;
            }
        }

        // 2. Track active fishing bobber
        FishingHook hook = player.fishing;
        if (hook == null || hook.isRemoved()) {
            trackedHookId = -1;
            hookInWaterTicks = 0;
            checkedOpenWaterThisCast = false;
            return;
        }

        // Skip this tick unless the player is actually holding a usable fishing rod in some hand
        InteractionHand rodHand = findActiveRodHand(player);
        if (rodHand == null) {
            return;
        }

        if (hook.getId() != trackedHookId) {
            trackedHookId = hook.getId();
            hookInWaterTicks = 0;
            checkedOpenWaterThisCast = false;
        }

        if (!hook.isInWater()) {
            hookInWaterTicks = 0;
            return;
        }

        hookInWaterTicks++;

        // 3. Open Water Detection (runs once per cast after bobber settles in water)
        if (!checkedOpenWaterThisCast && hookInWaterTicks >= SETTLE_TICKS_FOR_OPEN_WATER) {
            checkedOpenWaterThisCast = true;
            if (tweak.getBool("open_water_detection", true)) {
                checkAndWarnOpenWater(client, level, hook);
            }
        }

        // 4. Secondary bite detection via bobber vertical dip (fallback if sound is delayed/muted)
        if (hookInWaterTicks >= SETTLE_TICKS_FOR_MOTION) {
            Vec3 vel = hook.getDeltaMovement();
            boolean horizontalStill = Math.abs(vel.x) < 0.01 && Math.abs(vel.z) < 0.01;
            if (horizontalStill && vel.y <= -0.10) {
                tryReelAndScheduleRecast(player, gameMode, tweak, hook);
            }
        }
    }

    private static void tryReelAndScheduleRecast(LocalPlayer player, MultiPlayerGameMode gameMode,
                                             Tweak tweak, FishingHook hook) {
        if (pendingRecast || currentClientTicks - lastReelTicks < REEL_COOLDOWN_TICKS) {
            return;
        }

        InteractionHand rodHand = findActiveRodHand(player);
        if (rodHand == null) {
            return;
        }

        lastReelTicks = currentClientTicks;
        reeledHookId = hook.getId();
        trackedHookId = -1;
        hookInWaterTicks = 0;
        checkedOpenWaterThisCast = false;

        InteractionResult result = gameMode.useItem(player, rodHand);
        if (result.consumesAction()) {
            player.swing(rodHand, SwingAnimation.DEFAULT, true);
        }

        // Schedule recast only if the rod will still be safe to use after this catch
        ItemStack rodAfterReel = player.getItemInHand(rodHand);
        if (isUsableFishingRod(rodAfterReel)) {
            int recastDelayMs = tweak.getInt("recast_delay", 1500);
            recastHand = rodHand;
            recastTicksRemaining = Math.max(1, recastDelayMs / 50);
            pendingRecast = true;
        } else {
            clearPendingRecast();
        }
    }

    private static void checkAndWarnOpenWater(Minecraft client, Level level, FishingHook hook) {
        BlockPos hookPos = hook.blockPosition();
        if (isOpenWater(level, hookPos)) {
            warnedNotOpenWater = false;
            lastWarnedPos = null;
            return;
        }

        if (lastWarnedPos != null && lastWarnedPos.distSqr(hookPos) > 4.0) {
            warnedNotOpenWater = false;
        }

        if (!warnedNotOpenWater) {
            warnedNotOpenWater = true;
            lastWarnedPos = hookPos.immutable();
            Component warning = Component.translatable("message.world_tweaks.auto_fishing.not_open_water")
                    .withColor(TextColor.GRAY).withStyle(ChatFormatting.ITALIC);
            client.gui.hud.setOverlayMessage(warning, false);
        }
    }

    private static boolean isOpenWater(Level level, BlockPos hookPos) {
        BlockPos center = level.getFluidState(hookPos).is(WATER) ? hookPos : hookPos.below();
        OpenWaterType previousLayer = OpenWaterType.INVALID;
        int cx = center.getX();
        int cy = center.getY();
        int cz = center.getZ();

        for (int dy = -1; dy <= 2; dy++) {
            OpenWaterType layerType = getOpenWaterTypeForArea(
                    level,
                    cx - 2, cy + dy, cz - 2,
                    cx + 2, cy + dy, cz + 2
            );
            switch (layerType) {
                case INVALID -> {
                    return false;
                }
                case ABOVE_WATER -> {
                    if (previousLayer == OpenWaterType.INVALID) {
                        return false;
                    }
                }
                case INSIDE_WATER -> {
                    if (previousLayer == OpenWaterType.ABOVE_WATER) {
                        return false;
                    }
                }
            }
            previousLayer = layerType;
        }
        return true;
    }

    private static OpenWaterType getOpenWaterTypeForArea(Level level, int x1, int y1, int z1, int x2, int y2, int z2) {
        OpenWaterType areaType = null;
        for (BlockPos pos : BlockPos.betweenClosed(x1, y1, z1, x2, y2, z2)) {
            OpenWaterType blockType = getOpenWaterTypeForBlock(level, pos);
            if (areaType == null) {
                areaType = blockType;
            } else if (areaType != blockType) {
                return OpenWaterType.INVALID;
            }
            if (areaType == OpenWaterType.INVALID) {
                return OpenWaterType.INVALID;
            }
        }
        return areaType != null ? areaType : OpenWaterType.INVALID;
    }

    private static OpenWaterType getOpenWaterTypeForBlock(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.isAir() && !state.is(Blocks.LILY_PAD)) {
            FluidState fluid = state.getFluidState();
            return (fluid.is(WATER) && fluid.isSource() && state.getCollisionShape(level, pos).isEmpty())
                    ? OpenWaterType.INSIDE_WATER
                    : OpenWaterType.INVALID;
        }
        return OpenWaterType.ABOVE_WATER;
    }

    private static InteractionHand findActiveRodHand(LocalPlayer player) {
        if (isUsableFishingRod(player.getMainHandItem())) {
            return InteractionHand.MAIN_HAND;
        }
        if (isUsableFishingRod(player.getOffhandItem())) {
            return InteractionHand.OFF_HAND;
        }
        return null;
    }

    private static boolean isUsableFishingRod(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof FishingRodItem;
    }

    private static void clearPendingRecast() {
        pendingRecast = false;
        reeledHookId = -1;
        recastTicksRemaining = 0;
    }

    private static void resetState() {
        trackedHookId = -1;
        hookInWaterTicks = 0;
        checkedOpenWaterThisCast = false;
        warnedNotOpenWater = false;
        lastWarnedPos = null;
        clearPendingRecast();
        lastReelTicks = 0;
        currentClientTicks = 0;
    }
}