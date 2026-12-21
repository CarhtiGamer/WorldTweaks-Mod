package gay.carhti.world_tweaks.tweaks.utility;

import gay.carhti.world_tweaks.utils.Tweak;
import gay.carhti.world_tweaks.utils.TweakRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Auto Clutch: when falling toward an unsafe surface, automatically places a clutch block
 * (slime, hay bale, cobweb, scaffolding, twisting vines) or scoops water / powder snow to
 * soften the landing.
 */
public final class AutoClutchTweak {
    private static final int NO_SLOT = -1;
    private static final float MANUAL_MIN_PITCH = 80.0f;
    private static final float MANUAL_MAX_PITCH = 90.0f;
    private static final double MAX_RAYCAST_DEPTH = 10.0;
    private static final int FLUID_PICKUP_TIMEOUT_TICKS = 45;

    private enum PostClutchAction {
        NONE,
        PICKUP_FLUID,
        WAIT_SWAP_BACK
    }

    /**
     * The seven items the Auto Clutch tweak can use. Declaration order is
     * the preference order when several are in the hotbar at once.
     */
    private enum ClutchItem {
        WATER_BUCKET(Items.WATER_BUCKET, true),
        POWDER_SNOW_BUCKET(Items.POWDER_SNOW_BUCKET, true),
        SLIME_BLOCK(Items.SLIME_BLOCK, false),
        HAY_BALE(Items.HAY_BLOCK, false),
        COBWEB(Items.COBWEB, false),
        SCAFFOLDING(Items.SCAFFOLDING, false),
        TWISTING_VINES(Items.TWISTING_VINES, false);

        private static final ClutchItem[] PRIORITY_ORDER = values();

        private final Item item;
        private final boolean fluid;

        ClutchItem(Item item, boolean fluid) {
            this.item = item;
            this.fluid = fluid;
        }

        public boolean isFluid() {
            return fluid;
        }

        /** Highest-priority clutch item this stack represents, or null. */
        static ClutchItem of(ItemStack stack) {
            if (stack.isEmpty()) {
                return null;
            }
            for (ClutchItem clutchItem : PRIORITY_ORDER) {
                if (stack.is(clutchItem.item)) {
                    return clutchItem;
                }
            }
            return null;
        }

        /**
         * Single pass over the hotbar returning the slot holding the
         * highest-priority clutch item. Water bucket is skipped unless
         * {@code allowWater}; scaffolding is skipped unless
         * {@code allowScaffolding}. Returns -1 when nothing is available.
         */
        static int findBestSlot(Inventory inventory, boolean allowWater, boolean allowScaffolding) {
            int bestSlot = -1;
            int bestRank = PRIORITY_ORDER.length;
            int hotbarSize = Inventory.getSelectionSize();
            for (int slot = 0; slot < hotbarSize; slot++) {
                ClutchItem clutchItem = of(inventory.getItem(slot));
                if (clutchItem == null
                        || (clutchItem == WATER_BUCKET && !allowWater)
                        || (clutchItem == SCAFFOLDING && !allowScaffolding)) {
                    continue;
                }
                int rank = clutchItem.ordinal();
                if (rank < bestRank) {
                    bestRank = rank;
                    bestSlot = slot;
                }
            }
            return bestSlot;
        }
    }

    private static int savedPreviousSlot = NO_SLOT;
    private static int clutchSlotUsed = NO_SLOT;
    private static boolean swappedThisFall = false;
    private static boolean autoSneakForced = false;

    private static PostClutchAction postAction = PostClutchAction.NONE;
    private static BlockPos placedPos = null;
    private static BlockPos fallbackPos = null;
    private static int postActionTicks = 0;
    private static int landedTicks = 0;

    private AutoClutchTweak() {}

    public static void onClientTick(Minecraft client) {
        LocalPlayer player = client.player;
        MultiPlayerGameMode gameMode = client.gameMode;
        ClientPacketListener connection = client.getConnection();
        Level level = client.level;

        if (player == null || gameMode == null || connection == null || level == null) {
            stopForcedSneak(client);
            resetState();
            return;
        }

        Tweak tweak = TweakRegistry.CLUTCH_READY_SWAP;
        if (tweak == null || !tweak.isEnabled()) {
            stopForcedSneak(client);
            resetState();
            return;
        }

        boolean swapBack = tweak.getBool("swap_back", true);
        boolean silentClutch = tweak.getBool("silent_clutch", false);
        boolean autoSneak = tweak.getBool("auto_sneak", true);

        // Auto-sneak: hold Shift from the ready-swap until the clutch finishes
        if (autoSneak && isClutchInProgress()) {
            client.options.keyShift.setDown(true);
            autoSneakForced = true;
        } else if (autoSneakForced) {
            client.options.keyShift.setDown(false);
            autoSneakForced = false;
        }

        // 1. Process any active post-clutch action (water scoop-back or swap-back)
        if (postAction != PostClutchAction.NONE) {
            handlePostClutchAction(level, player, gameMode, connection, swapBack);
            return;
        }

        // 2. If grounded or safe without a pending post-action, restore slot if we ready-swapped early
        if (isGroundedOrSafe(player)) {
            if (swappedThisFall && swapBack) {
                restorePreviousSlot(player, false);
            }
            stopForcedSneak(client);
            resetState();
            return;
        }

        if (client.gui.screen() != null || player.isSpectator() || player.getAbilities().mayfly) {
            return;
        }

        if (!silentClutch) {
            float pitch = player.getXRot();
            if (pitch < MANUAL_MIN_PITCH || pitch > MANUAL_MAX_PITCH) {
                return;
            }
        }

        double vy = player.getDeltaMovement().y;
        if (vy >= -0.15 || player.fallDistance <= 0.0f) {
            return;
        }

        // 3. Multi-point downward raycast (center + 4 hitbox corners) for ledge/edge reliability
        BlockHitResult landingHit = findHighestLandingHit(level, player);
        if (landingHit == null) {
            return;
        }

        BlockPos groundPos = landingHit.getBlockPos();
        if (isSafeLandingSurface(level, groundPos)) {
            return;
        }

        double distanceToGround = player.getY() - landingHit.getLocation().y;
        if (distanceToGround < 0.0) {
            return;
        }

        double minFallDistance = tweak.getDouble("min_fall_distance", 5.0);
        double predictedTotalFall = player.fallDistance + distanceToGround;
        if (predictedTotalFall < minFallDistance) {
            return;
        }

        boolean allowWater = level.dimension() != Level.NETHER;
        boolean allowScaffolding = autoSneak;

        // 4. Ready-swap early when approaching ground
        double readyDistance = Math.max(6.5, -vy * 4.5);
        if (distanceToGround > readyDistance) {
            return;
        }

        Inventory inv = player.getInventory();
        int selectedSlot = inv.getSelectedSlot();
        ClutchItem selectedItem = ClutchItem.of(inv.getItem(selectedSlot));
        boolean selectedUsable = selectedItem != null
                && (selectedItem != ClutchItem.WATER_BUCKET || allowWater)
                && (selectedItem != ClutchItem.SCAFFOLDING || allowScaffolding);
        int targetSlot = selectedUsable
                ? selectedSlot
                : ClutchItem.findBestSlot(inv, allowWater, allowScaffolding);
        if (targetSlot == NO_SLOT) {
            return;
        }

        if (targetSlot != selectedSlot) {
            if (!swappedThisFall) {
                savedPreviousSlot = selectedSlot;
            }
            inv.setSelectedSlot(targetSlot);
            clutchSlotUsed = targetSlot;
            swappedThisFall = true;
        } else if (!swappedThisFall) {
            clutchSlotUsed = selectedSlot;
        }

        // 5. Execute placement once the top surface is within reach and close enough to impact
        ItemStack activeStack = inv.getItem(targetSlot);
        ClutchItem clutchItem = ClutchItem.of(activeStack);
        if (clutchItem == null) {
            return;
        }

        Vec3 placeVec = new Vec3(
                groundPos.getX() + 0.5,
                groundPos.getY() + 1.0,
                groundPos.getZ() + 0.5
        );
        double reach = player.blockInteractionRange();
        double maxReach = Math.max(2.5, reach - 0.1);
        if (player.getEyePosition().distanceToSqr(placeVec) > maxReach * maxReach) {
            return;
        }

        double nextTickFall = (-vy + 0.08) * 0.98;
        double placeTriggerDist = Math.max(2.4, nextTickFall * 1.4);
        if (distanceToGround > placeTriggerDist) {
            return;
        }

        boolean isFluid = clutchItem.isFluid();

        BlockHitResult topFaceHit = new BlockHitResult(placeVec, Direction.UP, groundPos, false);
        boolean placed = executeClutchPlacement(player, gameMode, connection, activeStack, topFaceHit, silentClutch);
        if (!placed) {
            return;
        }

        postActionTicks = 0;
        landedTicks = 0;
        placedPos = groundPos.above();
        fallbackPos = groundPos;
        postAction = isFluid ? PostClutchAction.PICKUP_FLUID : PostClutchAction.WAIT_SWAP_BACK;
    }

    private static void handlePostClutchAction(Level level, LocalPlayer player, MultiPlayerGameMode gameMode,
                                               ClientPacketListener connection, boolean swapBack) {
        postActionTicks++;

        switch (postAction) {
            case PICKUP_FLUID -> handleFluidPickup(level, player, gameMode, connection, swapBack);
            case WAIT_SWAP_BACK -> {
                if (isGroundedOrSafe(player) || postActionTicks >= 3 || player.getDeltaMovement().y > 0.1) {
                    finishPostAction(player, swapBack, false);
                }
            }
            case NONE -> {}
        }
    }

    private static void handleFluidPickup(Level level, LocalPlayer player, MultiPlayerGameMode gameMode,
                                          ClientPacketListener connection, boolean swapBack) {
        if (postActionTicks > FLUID_PICKUP_TIMEOUT_TICKS || clutchSlotUsed < 0 || clutchSlotUsed >= Inventory.getSelectionSize()) {
            finishPostAction(player, swapBack, true);
            return;
        }

        Inventory inv = player.getInventory();
        ItemStack bucketStack = inv.getItem(clutchSlotUsed);

        if (isFullClutchBucket(bucketStack)) {
            finishPostAction(player, swapBack, true);
            return;
        }
        if (!bucketStack.is(Items.BUCKET)) {
            finishPostAction(player, swapBack, false);
            return;
        }

        boolean landedSafely = (player.isInWater() || player.onGround()) && player.fallDistance == 0.0f;
        if (!landedSafely) {
            return;
        }
        landedTicks++;
        if (landedTicks < 2) {
            return;
        }

        BlockPos fluidPos = findPlacedClutchSource(level);
        if (fluidPos == null) {
            if (landedTicks >= 4) {
                finishPostAction(player, swapBack, true);
            }
            return;
        }

        Vec3 targetCenter = new Vec3(fluidPos.getX() + 0.5, fluidPos.getY() + 0.5, fluidPos.getZ() + 0.5);
        double reach = player.blockInteractionRange();
        if (player.getEyePosition().distanceToSqr(targetCenter) > reach * reach) {
            finishPostAction(player, swapBack, true);
            return;
        }

        if (inv.getSelectedSlot() != clutchSlotUsed) {
            inv.setSelectedSlot(clutchSlotUsed);
        }

        boolean scooped = runWithSilentAim(player, connection, targetCenter, true,
                () -> gameMode.useItem(player, InteractionHand.MAIN_HAND).consumesAction());
        if (scooped) {
            player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
        }

        if (isFullClutchBucket(inv.getItem(clutchSlotUsed))) {
            finishPostAction(player, swapBack, true);
        }
    }

    private static boolean isFullClutchBucket(ItemStack stack) {
        return stack.is(Items.WATER_BUCKET) || stack.is(Items.POWDER_SNOW_BUCKET);
    }

    private static void finishPostAction(LocalPlayer player, boolean swapBack, boolean forceRestore) {
        if (swappedThisFall && swapBack) {
            restorePreviousSlot(player, forceRestore);
        }
        Minecraft client = Minecraft.getInstance();
        stopForcedSneak(client);
        resetState();
    }

    private static BlockPos findPlacedClutchSource(Level level) {
        if (placedPos != null && isClutchSource(level, placedPos)) {
            return placedPos;
        }
        if (fallbackPos != null && isClutchSource(level, fallbackPos)) {
            return fallbackPos;
        }
        return null;
    }

    private static boolean isClutchSource(Level level, BlockPos pos) {
        FluidState fluid = level.getFluidState(pos);
        if (fluid.is(FluidTags.WATER) && fluid.isSource()) {
            return true;
        }
        return level.getBlockState(pos).is(Blocks.POWDER_SNOW);
    }

    private static boolean executeClutchPlacement(LocalPlayer player, MultiPlayerGameMode gameMode,
                                                  ClientPacketListener connection, ItemStack stack,
                                                  BlockHitResult topFaceHit, boolean silentClutch) {
        ActionCallback placeTask;

        if (stack.is(Items.WATER_BUCKET) || stack.is(Items.POWDER_SNOW_BUCKET)) {
            placeTask = () -> {
                InteractionResult useRes = gameMode.useItem(player, InteractionHand.MAIN_HAND);
                if (useRes.consumesAction()) {
                    return true;
                }
                InteractionResult blockRes = gameMode.useItemOn(player, InteractionHand.MAIN_HAND, topFaceHit);
                return blockRes.consumesAction();
            };
        } else {
            placeTask = () -> gameMode.useItemOn(player, InteractionHand.MAIN_HAND, topFaceHit).consumesAction();
        }

        boolean placed = runWithSilentAim(player, connection, topFaceHit.getLocation(), silentClutch, placeTask);
        if (placed) {
            player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
        }
        return placed;
    }

    /** Interaction action that reports whether it was actually consumed. */
    @FunctionalInterface
    private interface ActionCallback {
        boolean call();
    }

    private static boolean runWithSilentAim(LocalPlayer player, ClientPacketListener connection, Vec3 target,
                                            boolean silentClutch, ActionCallback action) {
        if (!silentClutch) {
            return action.call();
        }

        float savedYRot = player.getYRot();
        float savedXRot = player.getXRot();
        float savedYRotO = player.yRotO;
        float savedXRotO = player.xRotO;

        Vec3 eye = player.getEyePosition();
        double dx = target.x - eye.x;
        double dy = target.y - eye.y;
        double dz = target.z - eye.z;
        double horizDist = Math.sqrt(dx * dx + dz * dz);

        float aimYaw = horizDist < 1.0E-5 ? savedYRot : (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float aimPitch = Math.clamp((float) (-Math.toDegrees(Math.atan2(dy, horizDist))), -90.0f, 90.0f);

        connection.send(new ServerboundMovePlayerPacket.Rot(
                aimYaw, aimPitch, player.onGround(), player.horizontalCollision
        ));
        player.setYRot(aimYaw);
        player.setXRot(aimPitch);

        try {
            return action.call();
        } finally {
            player.setYRot(savedYRot);
            player.setXRot(savedXRot);
            player.yRotO = savedYRotO;
            player.xRotO = savedXRotO;
            connection.send(new ServerboundMovePlayerPacket.Rot(
                    savedYRot, savedXRot, player.onGround(), player.horizontalCollision
            ));
        }
    }

    private static BlockHitResult findHighestLandingHit(Level level, LocalPlayer player) {
        double px = player.getX();
        double py = player.getY();
        double pz = player.getZ();
        double half = Math.max(0.05, player.getBbWidth() * 0.5 - 0.02);

        double[][] offsets = {
                {0.0, 0.0},
                {half, half},
                {half, -half},
                {-half, half},
                {-half, -half}
        };

        BlockHitResult bestHit = null;
        double highestY = Double.NEGATIVE_INFINITY;

        for (double[] off : offsets) {
            Vec3 start = new Vec3(px + off[0], py + 0.05, pz + off[1]);
            Vec3 end = new Vec3(px + off[0], py - MAX_RAYCAST_DEPTH, pz + off[1]);
            BlockHitResult hit = level.clip(new ClipContext(
                    start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player
            ));
            if (hit.getType() == HitResult.Type.BLOCK && hit.getLocation().y > highestY) {
                highestY = hit.getLocation().y;
                bestHit = hit;
            }
        }
        return bestHit;
    }

    private static boolean isSafeLandingSurface(Level level, BlockPos groundPos) {
        BlockPos abovePos = groundPos.above();
        if (level.getFluidState(groundPos).is(FluidTags.WATER)
                || level.getFluidState(abovePos).is(FluidTags.WATER)) {
            return true;
        }

        BlockState groundState = level.getBlockState(groundPos);
        BlockState aboveState = level.getBlockState(abovePos);
        return groundState.is(Blocks.SLIME_BLOCK)
                || groundState.is(Blocks.COBWEB)
                || groundState.is(Blocks.POWDER_SNOW)
                || aboveState.is(Blocks.COBWEB)
                || aboveState.is(Blocks.POWDER_SNOW);
    }

    private static boolean isGroundedOrSafe(LocalPlayer player) {
        return player.onGround()
                || player.isInWater()
                || player.isInLava()
                || player.isInPowderSnow
                || player.onClimbable()
                || player.isFallFlying()
                || player.isPassenger();
    }

    private static void restorePreviousSlot(LocalPlayer player, boolean forceRestore) {
        if (savedPreviousSlot < 0 || savedPreviousSlot >= Inventory.getSelectionSize()) {
            return;
        }
        Inventory inv = player.getInventory();
        if (forceRestore || inv.getSelectedSlot() == clutchSlotUsed) {
            inv.setSelectedSlot(savedPreviousSlot);
        }
    }

    private static boolean isClutchInProgress() {
        return swappedThisFall || postAction != PostClutchAction.NONE;
    }

    private static void stopForcedSneak(Minecraft client) {
        if (autoSneakForced) {
            client.options.keyShift.setDown(false);
            autoSneakForced = false;
        }
    }

    private static void resetState() {
        savedPreviousSlot = NO_SLOT;
        clutchSlotUsed = NO_SLOT;
        swappedThisFall = false;
        postAction = PostClutchAction.NONE;
        placedPos = null;
        fallbackPos = null;
        postActionTicks = 0;
        landedTicks = 0;
    }
}