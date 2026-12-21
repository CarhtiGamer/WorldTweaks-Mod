package gay.carhti.world_tweaks.tweaks.survival;

import gay.carhti.world_tweaks.core.WorldTweaksCore;
import gay.carhti.world_tweaks.utils.Tweak;
import gay.carhti.world_tweaks.utils.TweakRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.component.SwingAnimation;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Carry-on mobs: Shift-right-click an allowed mob to ride it invisibly, then right-click a
 * block to set it down. While carried, the mob is kept in sync on the server so it cannot
 * wander, target, or fall.
 */
public final class CarryOnTweak {
    private static final Map<UUID, UUID> CARRIED_MOBS = new HashMap<>();

    private static boolean allowPlayerMount = false;

    private CarryOnTweak() {}

    public static boolean isAllowingPlayerMount() {
        return allowPlayerMount && WorldTweaksCore.isIntegratedServerRunning();
    }

    /**
     * Used by EntityMixin to position a carried mob cleanly above the player's head.
     */
    public static boolean isCarriedPassenger(Entity vehicle, Entity passenger) {
        if (!(vehicle instanceof Player player) || !(passenger instanceof Mob mob)) {
            return false;
        }
        Tweak tweak = TweakRegistry.CARRY_ON;
        if (tweak == null || !tweak.isEnabled() || !WorldTweaksCore.isIntegratedServerRunning()) {
            return false;
        }
        if (vehicle.level().isClientSide()) {
            return player.getFirstPassenger() == mob && isAllowedMob(tweak, mob);
        }
        UUID carriedId = CARRIED_MOBS.get(player.getUUID());
        return carriedId != null && carriedId.equals(mob.getUUID());
    }

    /**
     * Fabric UseEntityCallback handler: Shift-right-click an allowed mob with an empty hand to pick it up.
     */
    public static InteractionResult onUseEntity(Player player, Level level, InteractionHand hand,
                                                Entity entity, EntityHitResult hitResult) {
        if (player == null || level == null || entity == null || hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (!WorldTweaksCore.isIntegratedServerRunning()) {
            return InteractionResult.PASS;
        }
        Tweak tweak = TweakRegistry.CARRY_ON;
        if (tweak == null || !tweak.isEnabled()) {
            return InteractionResult.PASS;
        }
        if (player.isSpectator() || !player.isShiftKeyDown() || !player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }

        // Let the client send the interact packet to the integrated server
        if (level.isClientSide()) {
            return InteractionResult.PASS;
        }

        if (!(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.PASS;
        }

        // A single pick-up click can reach us twice (once directly, once via a vanilla
        // interact packet). If we already mounted this exact mob, swallow the repeat; if a
        // different mob was clicked while one is already carried, defer to vanilla.
        UUID existingCarriedId = CARRIED_MOBS.get(serverPlayer.getUUID());
        if (existingCarriedId != null) {
            if (existingCarriedId.equals(entity.getUUID())) {
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        }

        if (!(entity instanceof Mob mob) || !canCarryMob(tweak, serverPlayer, mob)) {
            return InteractionResult.PASS;
        }

        boolean mounted;
        allowPlayerMount = true;
        try {
            mounted = mob.startRiding(serverPlayer, true, false);
        } finally {
            allowPlayerMount = false;
        }

        if (mounted) {
            CARRIED_MOBS.put(serverPlayer.getUUID(), mob.getUUID());
            mob.setTarget(null);
            mob.getNavigation().stop();
            mob.fallDistance = 0.0f;

            syncPassengers(serverPlayer);
            serverPlayer.swing(hand, SwingAnimation.DEFAULT, true);

            serverLevel.playSound(
                    null,
                    serverPlayer.getX(),
                    serverPlayer.getY(),
                    serverPlayer.getZ(),
                    SoundEvents.WOOD.placeSound().get(),
                    SoundSource.PLAYERS,
                    0.95f,
                    1.0f
            );
            return InteractionResult.SUCCESS;
        }

        return InteractionResult.PASS;
    }

    /**
     * Fabric UseBlockCallback handler: Right-click a block with an empty hand to place the carried mob down.
     */
    public static InteractionResult onUseBlock(Player player, Level level, InteractionHand hand, BlockHitResult hitResult) {
        if (player == null || level == null || hitResult == null || hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (!WorldTweaksCore.isIntegratedServerRunning()) {
            return InteractionResult.PASS;
        }
        Tweak tweak = TweakRegistry.CARRY_ON;
        if (tweak == null || !tweak.isEnabled()) {
            return InteractionResult.PASS;
        }
        if (player.isSpectator() || !player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }

        if (level.isClientSide()) {
            return InteractionResult.PASS;
        }

        if (!(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.PASS;
        }

        UUID mobId = CARRIED_MOBS.get(serverPlayer.getUUID());
        if (mobId == null) {
            return InteractionResult.PASS;
        }

        Mob carriedMob = findCarriedMob(serverPlayer, mobId);
        if (carriedMob == null) {
            CARRIED_MOBS.remove(serverPlayer.getUUID());
            return InteractionResult.PASS;
        }

        BlockPos clickedPos = hitResult.getBlockPos();
        Direction face = hitResult.getDirection();
        BlockState clickedState = serverLevel.getBlockState(clickedPos);
        BlockPos placePos = clickedState.canBeReplaced() ? clickedPos : clickedPos.relative(face);

        if (!serverLevel.getBlockState(placePos).getCollisionShape(serverLevel, placePos).isEmpty()) {
            return InteractionResult.FAIL;
        }

        CARRIED_MOBS.remove(serverPlayer.getUUID());
        carriedMob.stopRiding();

        double centeredX = placePos.getX() + 0.5;
        double centeredY = placePos.getY();
        double centeredZ = placePos.getZ() + 0.5;

        carriedMob.snapTo(centeredX, centeredY, centeredZ, serverPlayer.getYRot(), 0.0f);
        carriedMob.setYHeadRot(serverPlayer.getYRot());
        carriedMob.setYBodyRot(serverPlayer.getYRot());
        carriedMob.setDeltaMovement(Vec3.ZERO);
        carriedMob.fallDistance = 0.0f;

        syncPassengers(serverPlayer);
        serverPlayer.swing(hand, SwingAnimation.DEFAULT, true);

        serverLevel.playSound(
                null,
                centeredX,
                centeredY,
                centeredZ,
                SoundEvents.ITEM_PICKUP,
                SoundSource.PLAYERS,
                0.6f,
                1.0f
        );
        return InteractionResult.SUCCESS;
    }

    public static void onServerTick(MinecraftServer server) {
        if (!WorldTweaksCore.isIntegratedServerRunning() || CARRIED_MOBS.isEmpty()) {
            return;
        }

        Tweak tweak = TweakRegistry.CARRY_ON;
        boolean enabled = tweak != null && tweak.isEnabled();

        var it = CARRIED_MOBS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, UUID> entry = it.next();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null) {
                it.remove();
                continue;
            }

            Mob mob = findCarriedMob(player, entry.getValue());
            if (mob == null || !mob.isAlive()) {
                it.remove();
                continue;
            }

            if (!enabled || !player.isAlive() || player.isSpectator()) {
                it.remove();
                releaseMobAtPlayer(player, mob);
                continue;
            }

            mob.setTarget(null);
            mob.getNavigation().stop();
            mob.fallDistance = 0.0f;
            mob.setYRot(player.getYRot());
            mob.setYHeadRot(player.getYRot());
            mob.setYBodyRot(player.getYRot());
        }
    }

    public static void onServerStopping(MinecraftServer server) {
        for (Map.Entry<UUID, UUID> entry : CARRIED_MOBS.entrySet()) {
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player != null) {
                Mob mob = findCarriedMob(player, entry.getValue());
                if (mob != null) {
                    releaseMobAtPlayer(player, mob);
                }
            }
        }
        CARRIED_MOBS.clear();
    }

    private static void releaseMobAtPlayer(ServerPlayer player, Mob mob) {
        mob.stopRiding();
        BlockPos pos = player.blockPosition();
        mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, player.getYRot(), 0.0f);
        mob.setDeltaMovement(Vec3.ZERO);
        mob.fallDistance = 0.0f;
        syncPassengers(player);
    }

    private static Mob findCarriedMob(ServerPlayer player, UUID mobId) {
        for (Entity passenger : player.getPassengers()) {
            if (passenger instanceof Mob mob && mob.getUUID().equals(mobId)) {
                return mob;
            }
        }
        return null;
    }

    private static boolean canCarryMob(Tweak tweak, Player player, Mob mob) {
        if (!mob.isAlive() || mob.isPassenger() || mob.isVehicle()) {
            return false;
        }
        if (player.getFirstPassenger() instanceof Mob) {
            return false;
        }
        if (mob instanceof EnderDragon || mob instanceof WitherBoss || mob instanceof Warden) {
            return false;
        }
        return isAllowedMob(tweak, mob);
    }

    private static boolean isAllowedMob(Tweak tweak, Mob mob) {
        // Check villagers
        if (tweak.getBool("villagers", true) && (mob instanceof Villager || mob instanceof WanderingTrader)) {
            return true;
        }

        // Get the mob category for classification
        MobCategory category = mob.getType().getCategory();

        // Check passive mobs (CREATURE category includes most passive/neutral animals)
        if (tweak.getBool("passive_mobs", false) && isPassiveMob(mob, category)) {
            return true;
        }

        // Check neutral mobs
        if (tweak.getBool("neutral_mobs", false) && isNeutralMob(mob, category)) {
            return true;
        }

        // Check hostile mobs
        return tweak.getBool("hostile_mobs", false) && isHostileMob(mob, category);
    }

    private static boolean isPassiveMob(Mob mob, MobCategory category) {
        // Passive mobs are typically CREATURE category that are not neutral/hostile
        // Explicitly check for known passive entities to avoid including neutral ones
        if (category != MobCategory.CREATURE) {
            return false;
        }

        EntityType<?> type = mob.getType();
        // Exclude neutral mobs that are in CREATURE category
        if (type == EntityTypes.WOLF || type == EntityTypes.CAT || type == EntityTypes.OCELOT ||
            type == EntityTypes.FOX || type == EntityTypes.POLAR_BEAR || type == EntityTypes.PANDA ||
            type == EntityTypes.GOAT || type == EntityTypes.BEE || type == EntityTypes.DOLPHIN) {
            return false;
        }

        // Exclude villagers (handled separately)
        if (mob instanceof Villager || mob instanceof WanderingTrader) {
            return false;
        }

        // Exclude golems (neutral)
        if (type == EntityTypes.IRON_GOLEM || type == EntityTypes.SNOW_GOLEM) {
            return false;
        }

        // Exclude allay (utility mob)
        return type != EntityTypes.ALLAY;
    }

    private static boolean isNeutralMob(Mob mob, MobCategory category) {
        // Neutral mobs: wolves, cats, ocelots, foxes, polar bears, pandas, goats, bees, dolphins, iron golems, snow golems, spiders (cave spiders), endermen, piglins, zombified piglins
        EntityType<?> type = mob.getType();
        return type == EntityTypes.WOLF || type == EntityTypes.CAT || type == EntityTypes.OCELOT ||
               type == EntityTypes.FOX || type == EntityTypes.POLAR_BEAR || type == EntityTypes.PANDA ||
               type == EntityTypes.GOAT || type == EntityTypes.BEE || type == EntityTypes.DOLPHIN ||
               type == EntityTypes.IRON_GOLEM || type == EntityTypes.SNOW_GOLEM ||
               type == EntityTypes.SPIDER || type == EntityTypes.CAVE_SPIDER || type == EntityTypes.ENDERMAN ||
               type == EntityTypes.PIGLIN || type == EntityTypes.ZOMBIFIED_PIGLIN;
    }

    private static boolean isHostileMob(Mob mob, MobCategory category) {
        // Hostile mobs: MONSTER category plus some others
        if (category == MobCategory.MONSTER) {
            return true;
        }
        // Some hostile entities in other categories
        EntityType<?> type = mob.getType();
        return type == EntityTypes.VEX || type == EntityTypes.VINDICATOR || type == EntityTypes.EVOKER ||
               type == EntityTypes.ILLUSIONER || type == EntityTypes.PILLAGER || type == EntityTypes.RAVAGER ||
               type == EntityTypes.HOGLIN || type == EntityTypes.ZOGLIN || type == EntityTypes.BLAZE ||
               type == EntityTypes.CREEPER || type == EntityTypes.DROWNED || type == EntityTypes.HUSK ||
               type == EntityTypes.PHANTOM || type == EntityTypes.SILVERFISH || type == EntityTypes.SLIME ||
               type == EntityTypes.MAGMA_CUBE || type == EntityTypes.STRAY || type == EntityTypes.WITHER_SKELETON ||
               type == EntityTypes.ZOMBIE || type == EntityTypes.ZOMBIE_VILLAGER || type == EntityTypes.FROSTBITE ||
               type == EntityTypes.SHULKER || type == EntityTypes.GHAST || type == EntityTypes.WARDEN;
    }

    private static void syncPassengers(ServerPlayer player) {
        player.connection.send(new ClientboundSetPassengersPacket(player));
    }
}