package gay.carhti.world_tweaks.mixin.server;

import gay.carhti.world_tweaks.tweaks.survival.CarryOnTweak;
import gay.carhti.world_tweaks.tweaks.world.FireproofArmorStandTweak;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityMixin {
    @Shadow
    public abstract double getX();

    @Shadow
    public abstract double getY();

    @Shadow
    public abstract double getZ();

    @Shadow
    public abstract float getBbHeight();

    /**
     * Allows Carry On to mount a mob onto a ServerPlayer despite EntityType.PLAYER.canSerialize() returning false.
     */
    @Redirect(
            method = "startRiding(Lnet/minecraft/world/entity/Entity;ZZ)Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/EntityType;canSerialize()Z")
    )
    private boolean worldTweaks$allowCarryOnPlayerMount(EntityType<?> entityType) {
        if (CarryOnTweak.isAllowingPlayerMount()) {
            return true;
        }
        return entityType.canSerialize();
    }

    /**
     * Positions the carried mob cleanly above the carrying player's head and aligns its rotation.
     */
    @Inject(
            method = "positionRider(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity$MoveFunction;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void worldTweaks$positionCarriedMobOverhead(Entity passenger, Entity.MoveFunction moveFunction, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (CarryOnTweak.isCarriedPassenger(self, passenger)) {
            double overheadY = this.getY() + this.getBbHeight() + 0.12;
            moveFunction.accept(passenger, this.getX(), overheadY, this.getZ());
            passenger.setYRot(self.getYRot());
            passenger.setYHeadRot(self.getYRot());
            passenger.setYBodyRot(self.getYRot());
            passenger.setDeltaMovement(Vec3.ZERO);
            ci.cancel();
        }
    }

    /**
     * Makes Armor Stands immune to fire/lava ignition and tick damage when Fireproof Armor Stand is enabled.
     * Injected into Entity.fireImmune() since ArmorStand inherits this method from Entity.
     */
    @Inject(method = "fireImmune", at = @At("HEAD"))
    private void worldTweaks$fireproofArmorStand(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof ArmorStand) {
            FireproofArmorStandTweak.isEnabled();
        }
    }
}