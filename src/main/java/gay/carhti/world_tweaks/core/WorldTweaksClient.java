package gay.carhti.world_tweaks.core;

import com.mojang.blaze3d.platform.InputConstants;
import gay.carhti.world_tweaks.config.YaclConfigScreen;
import gay.carhti.world_tweaks.tweaks.utility.AutoToolTweak;
import gay.carhti.world_tweaks.tweaks.utility.AutoClutchTweak;
import gay.carhti.world_tweaks.tweaks.utility.ElytraHotSwapTweak;
import gay.carhti.world_tweaks.tweaks.utility.MaceAttackTweak;
import gay.carhti.world_tweaks.tweaks.survival.AutoFishingTweak;
import gay.carhti.world_tweaks.tweaks.utility.SafetyThresholdTweak;
import gay.carhti.world_tweaks.tweaks.visual.DurabilityTooltipTweak;
import gay.carhti.world_tweaks.tweaks.visual.LongerChatHistoryTweak;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;

public class WorldTweaksClient implements ClientModInitializer {
    private static final KeyMapping.Category KEY_CATEGORY =
            KeyMapping.Category.register(WorldTweaksCore.id("general"));

    private static KeyMapping openConfigKey;

    @Override
    public void onInitializeClient() {
        boolean modMenuLoaded = FabricLoader.getInstance().isModLoaded("modmenu");

        openConfigKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.world_tweaks.open_config",
                InputConstants.Type.KEYBOARD,
                InputConstants.KEY_RSHIFT,
                KEY_CATEGORY
        ));

        ClientLifecycleEvents.CLIENT_STOPPING.register(_ -> LongerChatHistoryTweak.saveToDisk());

        // Registered once on client init (NOT inside END_CLIENT_TICK)
        ItemTooltipCallback.EVENT.register(DurabilityTooltipTweak::onItemTooltip);

        if (!modMenuLoaded && !WorldTweaksCore.isIntegratedServerRunning()) {
            ClientCommandRegistrationCallback.EVENT.register((dispatcher, _) -> dispatcher.register(ClientCommands.literal("worldtweaks")
                    .executes(context -> {
                        var client = net.minecraft.client.Minecraft.getInstance();
                        if (client.gui.screen() == null) {
                            client.gui.setScreen(YaclConfigScreen.create(null));
                            context.getSource().sendFeedback(Component.translatable("command.world_tweaks.opened_config"));
                        }
                        return 1;
                    })
            ));
        }

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!WorldTweaksCore.isIntegratedServerRunning()) {
                return;
            }
            while (openConfigKey.consumeClick()) {
                if (client.gui.screen() == null) {
                    client.gui.setScreen(YaclConfigScreen.create(null));
                }
            }

            ElytraHotSwapTweak.onClientTick(client);
            AutoClutchTweak.onClientTick(client);
            AutoToolTweak.onClientTick(client);
            AutoFishingTweak.onClientTick(client);
            SafetyThresholdTweak.onClientTick(client);
            MaceAttackTweak.onClientTick(client);
            LongerChatHistoryTweak.ensureHistoryLoaded(client);
        });
    }
}
