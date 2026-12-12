package com.speleonautics.mixin;

import com.speleonautics.compat.harness.HarnessPortalTransfer;
import com.speleonautics.compat.harness.HarnessSeatedCollision;
import com.speleonautics.compat.harness.HarnessSubLevelManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Entity.class, remap = false)
public abstract class HarnessCarrierMixin {
    @Unique
    private HarnessPortalTransfer speleonautics$harnessTransfer;

    @Inject(method = "fudgePositionAfterSizeChange", at = @At("HEAD"), cancellable = true)
    private void speleonautics$keepHarnessFeetInPlace(EntityDimensions previous, CallbackInfoReturnable<Boolean> callback) {
        if (HarnessSeatedCollision.isControlledRefresh((Entity) (Object) this)) {
            callback.setReturnValue(true);
        }
    }

    @Inject(method = "collide", at = @At("RETURN"), cancellable = true)
    private void speleonautics$limitHarnessMovement(Vec3 requested, CallbackInfoReturnable<Vec3> callback) {
        Vec3 movement = callback.getReturnValue();
        Vec3 allowed = HarnessSubLevelManager.limitMovement((Entity) (Object) this, movement);
        if (allowed != movement) {
            callback.setReturnValue(allowed);
        }
    }

    @Inject(method = "changeDimension", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;getPassengers()Ljava/util/List;"), cancellable = true)
    private void speleonautics$prepareHarnessTransfer(DimensionTransition transition,
            CallbackInfoReturnable<Entity> callback) {
        Entity entity = (Entity) (Object) this;
        if (!HarnessPortalTransfer.needsTransfer(entity, transition)) {
            return;
        }
        this.speleonautics$harnessTransfer = HarnessPortalTransfer.prepare((LivingEntity) entity, transition);
        if (this.speleonautics$harnessTransfer == null) {
            callback.setReturnValue(null);
        }
    }

    @Inject(method = "changeDimension", at = @At("RETURN"))
    private void speleonautics$finishHarnessTransfer(DimensionTransition transition,
            CallbackInfoReturnable<Entity> callback) {
        HarnessPortalTransfer transfer = this.speleonautics$harnessTransfer;
        if (transfer != null) {
            this.speleonautics$harnessTransfer = null;
            transfer.finish(callback.getReturnValue());
        }
    }
}
