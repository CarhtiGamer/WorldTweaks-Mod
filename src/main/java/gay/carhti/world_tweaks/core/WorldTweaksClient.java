package gay.carhti.world_tweaks.core;

import gay.carhti.world_tweaks.tweaks.utility.AutoToolTweak;
import gay.carhti.world_tweaks.tweaks.utility.AutoClutchTweak;
import gay.carhti.world_tweaks.tweaks.utility.ElytraHotSwapTweak;
import gay.carhti.world_tweaks.tweaks.utility.MaceAttackTweak;
import gay.carhti.world_tweaks.tweaks.survival.AutoFishingTweak;
import gay.carhti.world_tweaks.tweaks.utility.SafetyThresholdTweak;
import gay.carhti.world_tweaks.tweaks.visual.DurabilityTooltipTweak;
import gay.carhti.world_tweaks.tweaks.visual.LongerChatHistoryTweak;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;

public class WorldTweaksClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        ClientLifecycleEvents.CLIENT_STOPPING.register(_ -> LongerChatHistoryTweak.saveToDisk());

        // Registered once on client init (NOT inside END_CLIENT_TICK)
        ItemTooltipCallback.EVENT.register(DurabilityTooltipTweak::onItemTooltip);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!WorldTweaksCore.isIntegratedServerRunning()) {
                return;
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
