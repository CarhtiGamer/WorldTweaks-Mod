package gay.carhti.world_tweaks.mixin.server;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import gay.carhti.world_tweaks.tweaks.world.BetterHardcoreTweak;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.GameType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;


@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImplMixin {

    @WrapOperation(
            method = "handleClientCommand",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerPlayer;setGameMode(Lnet/minecraft/world/level/GameType;)Z"
            )
    )
    private boolean worldTweaks$allowRespawnGameMode(ServerPlayer player, GameType gameMode, Operation<Boolean> original) {
        if (gameMode == GameType.SPECTATOR && BetterHardcoreTweak.shouldKeepGameModeOnHardcoreRespawn(player)) {
            return false;
        }
        return original.call(player, gameMode);
    }

}
