package gay.carhti.world_tweaks.mixin.server;

import gay.carhti.world_tweaks.tweaks.world.LargerEnderChestTweak;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.level.block.EnderChestBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(EnderChestBlock.class)
public abstract class EnderChestBlockMixin {
    @ModifyArg(method = "useWithoutItem",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/player/Player;openMenu(Lnet/minecraft/world/MenuProvider;)Ljava/util/OptionalInt;"))
    private MenuProvider worldTweaks$sixRowEnderChestMenu(MenuProvider original) {
        if (!LargerEnderChestTweak.isEnabled()) {
            return original;
        }

        // Pick the row count from the live container, not just the flag: the container is
        // sized at login, so the flag may have changed since. ChestMenu throws IAE on open
        // when its container is smaller than rows * 9.
        return new SimpleMenuProvider(
                (syncId, playerInventory, player) -> {
                    Container enderChest = player.getEnderChestInventory();
                    return enderChest.getContainerSize() >= 54
                            ? ChestMenu.sixRows(syncId, playerInventory, enderChest)
                            : ChestMenu.threeRows(syncId, playerInventory, enderChest);
                },
                Component.translatable("container.enderchest")
        );
    }
}
