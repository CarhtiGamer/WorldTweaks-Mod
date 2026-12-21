package gay.carhti.world_tweaks.tweaks.survival;

import gay.carhti.world_tweaks.core.WorldTweaksCore;
import gay.carhti.world_tweaks.utils.Tweak;
import gay.carhti.world_tweaks.utils.TweakRegistry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.boat.AbstractChestBoat;
import net.minecraft.world.item.ItemStack;

/**
 * Instant Boat Pickup: sneaking off a boat grabs it into the player's inventory (along with
 * its chest contents, if any) instead of leaving the boat behind.
 */
public final class InstantBoatPickupTweak {
    private InstantBoatPickupTweak() {}

    /**
     * Runs at HEAD of ServerPlayer#stopRiding to capture the boat if the player is sneaking off it.
     */
    public static AbstractBoat captureBoatOnDismount(ServerPlayer player) {
        Tweak tweak = TweakRegistry.INSTANT_BOAT_PICKUP;
        if (tweak == null || !tweak.isEnabled() || !WorldTweaksCore.isIntegratedServerRunning()) {
            return null;
        }
        if (player == null || player.isSpectator() || !player.isShiftKeyDown()) {
            return null;
        }

        Entity vehicle = player.getVehicle();
        if (!(vehicle instanceof AbstractBoat boat) || boat.isRemoved()) {
            return null;
        }

        // Only auto-pick up when no other passenger is still riding the boat
        if (boat.getPassengers().size() != 1 || boat.getFirstPassenger() != player) {
            return null;
        }

        return boat;
    }

    /**
     * Runs at RETURN of ServerPlayer#stopRiding after the player has safely dismounted.
     */
    public static void pickupCapturedBoat(ServerPlayer player, AbstractBoat boat) {
        if (player == null || boat == null || boat.isRemoved()) {
            return;
        }
        ServerLevel serverLevel = player.level();

        if (!player.getAbilities().instabuild) {
            if (boat instanceof AbstractChestBoat chestBoat) {
                Containers.dropContents(serverLevel, boat, chestBoat);
                chestBoat.clearContent();
            }

            ItemStack drop = boat.getPickResult();
            if (!drop.isEmpty()) {
                if (!player.getInventory().add(drop)) {
                    Containers.dropItemStack(serverLevel, player.getX(), player.getY(), player.getZ(), drop);
                }
            }
        }

        serverLevel.playSound(
                null,
                boat.getX(),
                boat.getY(),
                boat.getZ(),
                SoundEvents.WOOD.breakSound().get(),
                SoundSource.PLAYERS,
                0.9f,
                1.0f
        );
        boat.discard();
    }
}