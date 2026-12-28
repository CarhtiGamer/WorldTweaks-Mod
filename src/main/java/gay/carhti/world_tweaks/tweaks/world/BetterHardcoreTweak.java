package gay.carhti.world_tweaks.tweaks.world;

import gay.carhti.world_tweaks.core.WorldTweaksCore;
import gay.carhti.world_tweaks.utils.Tweak;
import gay.carhti.world_tweaks.utils.TweakRegistry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.GameType;

public final class BetterHardcoreTweak {
    private static final double DEFAULT_MAX_HEALTH = 20.0D;

    private BetterHardcoreTweak() {}

    public static boolean isEnabled() {
        Tweak tweak = TweakRegistry.BETTER_HARDCORE;
        return WorldTweaksCore.isIntegratedServerRunning()
                && tweak != null
                && tweak.isEnabled();
    }

    private static boolean isHardcoreAllowed(ServerPlayer player, Tweak tweak) {
        if (!tweak.getBool("hardcore_mode_only", true)) {
            return true;
        }
        player.level();
        return player.level().getServer().isHardcore();
    }

    public static boolean isEliminated(double currentBaseHealth) {
        Tweak tweak = TweakRegistry.BETTER_HARDCORE;
        if (tweak == null) {
            return false;
        }
        int minHearts = tweak.getInt("min_hearts", 1);
        if (minHearts > 0) {
            return false;
        }
        int maxHeartsLose = tweak.getInt("max_hearts_lose", 2);
        return (currentBaseHealth - (2.0D * maxHeartsLose)) <= 0.0D;
    }

    public static boolean shouldKeepGameModeOnHardcoreRespawn(ServerPlayer player) {
        Tweak tweak = TweakRegistry.BETTER_HARDCORE;
        if (!isEnabled() || tweak == null || !isHardcoreAllowed(player, tweak)) {
            return false;
        }
        AttributeInstance maxHealthAttr = player.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealthAttr == null) {
            return false;
        }
        int minHearts = tweak.getInt("min_hearts", 1);
        return minHearts > 0 || maxHealthAttr.getBaseValue() > 0.0D;
    }


    public static void onPlayerDeath(ServerPlayer player) {
        Tweak tweak = TweakRegistry.BETTER_HARDCORE;
        if (!isEnabled() || tweak == null || !isHardcoreAllowed(player, tweak)) {
            return;
        }

        GameType gameMode = player.gameMode.getGameModeForPlayer();
        if (gameMode != GameType.SURVIVAL && gameMode != GameType.ADVENTURE) {
            return;
        }

        AttributeInstance maxHealthAttr = player.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealthAttr == null) {
            return;
        }

        int maxHeartsLose = tweak.getInt("max_hearts_lose", 2);
        int minHearts = tweak.getInt("min_hearts", 1);

        double currentBase = maxHealthAttr.getBaseValue();
        double nextBase = currentBase - (2.0D * maxHeartsLose);

        if (nextBase <= 0.0D && minHearts == 0) {
            maxHealthAttr.setBaseValue(DEFAULT_MAX_HEALTH);
            player.setGameMode(GameType.SPECTATOR);
            return;
        }

        double minHealthPoints = 2.0D * minHearts;
        maxHealthAttr.setBaseValue(Math.max(nextBase, minHealthPoints));
    }

    public static void onPlayerRespawn(ServerPlayer oldPlayer, ServerPlayer newPlayer, boolean alive) {
        Tweak tweak = TweakRegistry.BETTER_HARDCORE;
        if (!isEnabled() || alive || tweak == null || !isHardcoreAllowed(newPlayer, tweak)) {
            return;
        }

        GameType oldMode = oldPlayer.gameMode.getGameModeForPlayer();
        if (oldMode == GameType.SPECTATOR) {
            var server = newPlayer.level().getServer();
            server.execute(() -> newPlayer.setGameMode(GameType.SPECTATOR));
            return;
        }

        AttributeInstance oldAttr = oldPlayer.getAttribute(Attributes.MAX_HEALTH);
        AttributeInstance newAttr = newPlayer.getAttribute(Attributes.MAX_HEALTH);
        if (oldAttr != null && newAttr != null) {
            newAttr.setBaseValue(oldAttr.getBaseValue());
        }

        newPlayer.setHealth(newPlayer.getMaxHealth());

        if (oldMode == GameType.SURVIVAL || oldMode == GameType.ADVENTURE) {
            var server = newPlayer.level().getServer();
            server.execute(() -> {
                if (newPlayer.isAlive()) {
                    newPlayer.setGameMode(oldMode);
                    newPlayer.setHealth(newPlayer.getMaxHealth());
                }
            });
        }
    }


    public static void onItemFinishedUsing(ServerPlayer player, ItemStack stack) {
        Tweak tweak = TweakRegistry.BETTER_HARDCORE;
        if (!isEnabled() || tweak == null || !isHardcoreAllowed(player, tweak)) {
            return;
        }

        if (!tweak.getBool("restore_hearts", true)) {
            return;
        }

        TweakRegistry.RestoreHeartsItem mode = tweak.getEnum(
                "restore_hearts_item",
                TweakRegistry.RestoreHeartsItem.ENCHANTED_GOLDEN_APPLE
        );

        if (!matchesRestoreItem(stack, mode)) {
            return;
        }

        AttributeInstance maxHealthAttr = player.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealthAttr == null) {
            return;
        }

        int maxHearts = tweak.getInt("max_hearts", 10);
        int restoreAmount = tweak.getInt("restore_hearts_amount", 1);

        double maxHealthCap = 2.0D * maxHearts;
        double currentBase = maxHealthAttr.getBaseValue();
        if (currentBase >= maxHealthCap) {
            return;
        }

        double updatedBase = Math.min(maxHealthCap, currentBase + (2.0D * restoreAmount));
        maxHealthAttr.setBaseValue(updatedBase);
        player.heal((float) (2.0D * restoreAmount));
    }

    private static boolean matchesRestoreItem(ItemStack stack, TweakRegistry.RestoreHeartsItem mode) {
        return switch (mode) {
            case ENCHANTED_GOLDEN_APPLE -> stack.is(Items.ENCHANTED_GOLDEN_APPLE);
            case GOLDEN_APPLE -> stack.is(Items.GOLDEN_APPLE);
            case CUSTOM -> {
                CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
                if (customData == null) {
                    yield false;
                }
                CompoundTag tag = customData.copyTag();
                yield tag.getBooleanOr("can_restore_hearts", false);
            }
        };
    }
}
