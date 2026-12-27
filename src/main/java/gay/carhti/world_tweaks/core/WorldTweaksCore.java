package gay.carhti.world_tweaks.core;

import gay.carhti.world_tweaks.config.ConfigManager;
import gay.carhti.world_tweaks.tweaks.survival.AutoHarvestingTweak;
import gay.carhti.world_tweaks.tweaks.survival.CarryOnTweak;
import gay.carhti.world_tweaks.tweaks.survival.RemotePlateManager;
import gay.carhti.world_tweaks.tweaks.world.BetterHardcoreTweak;
import gay.carhti.world_tweaks.tweaks.world.RustingCopperTweak;
import gay.carhti.world_tweaks.utils.TweakRegistry;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class WorldTweaksCore implements ModInitializer {
    public static final String MOD_ID = "world_tweaks";
    public static final Logger LOGGER = LoggerFactory.getLogger("World Tweaks");
    private static volatile boolean SingleplayerRestriction = false;

    private static final RandomSource RANDOM = RandomSource.create();

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    public static boolean isIntegratedServerRunning() {
        return SingleplayerRestriction;
    }

    @Override
    public void onInitialize() {
        TweakRegistry.init();
        ConfigManager.load();

        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            if (server.isSingleplayer()) {
                SingleplayerRestriction = true;
            }
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            RemotePlateManager.onServerStopping(server);
            CarryOnTweak.onServerStopping(server);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(_ -> SingleplayerRestriction = false);

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            RemotePlateManager.onServerTick(server);
            CarryOnTweak.onServerTick(server);
        });

        ServerPlayerEvents.COPY_FROM.register(BetterHardcoreTweak::onPlayerRespawn);
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, _) -> {
            if (entity instanceof ServerPlayer serverPlayer) {
                BetterHardcoreTweak.onPlayerDeath(serverPlayer);
            }
        });

        UseEntityCallback.EVENT.register(CarryOnTweak::onUseEntity);

        if (RANDOM.nextInt(1000) == 1) {
            LOGGER.info("Meow :3 ".repeat(100));
        } else {
            LOGGER.info("World Tweaks initialized successfully!");
        }

        UseBlockCallback.EVENT.register((player, level, hand, hitResult) -> {
            InteractionResult carryResult = CarryOnTweak.onUseBlock(player, level, hand, hitResult);
            if (carryResult != InteractionResult.PASS) {
                return carryResult;
            }
            InteractionResult remoteResult = RemotePlateManager.onUseBlock(player, level, hand, hitResult);
            if (remoteResult != InteractionResult.PASS) {
                return remoteResult;
            }
            InteractionResult autoHarvestResult = AutoHarvestingTweak.onUseBlock(player, level, hand, hitResult);
            if (autoHarvestResult != InteractionResult.PASS) {
                return autoHarvestResult;
            }
            return RustingCopperTweak.onUseBlock(player, level, hand, hitResult);
        });
    }
}
