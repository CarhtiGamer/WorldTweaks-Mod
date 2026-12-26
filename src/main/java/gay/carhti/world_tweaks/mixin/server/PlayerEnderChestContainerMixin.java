package gay.carhti.world_tweaks.mixin.server;

import gay.carhti.world_tweaks.tweaks.world.LargerEnderChestTweak;
import net.minecraft.world.inventory.PlayerEnderChestContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(PlayerEnderChestContainer.class)
public abstract class PlayerEnderChestContainerMixin {
    // Static handler: it runs on the super() call, before this is initialized.
    // The size is fixed when the container is created, so changing the tweak needs a relog.
    @ModifyArg(method = "<init>",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/SimpleContainer;<init>(I)V"),
            index = 0)
    private static int worldTweaks$expandEnderChestSize(int originalSize) {
        return LargerEnderChestTweak.isEnabled() ? 54 : originalSize;
    }
}
