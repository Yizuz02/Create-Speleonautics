package com.speleonautics.mixin;

import com.speleonautics.compat.harness.HarnessEquipHandler;
import com.speleonautics.compat.harness.HarnessSeatedCollision;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.github.alexmodguy.alexscaves.server.entity.living.DinosaurEntity", remap = false)
public abstract class HarnessSitAnimationMixin {
    @Inject(method = "getSitProgress(F)F", at = @At("RETURN"), cancellable = true)
    private void speleonautics$renderAcceptedSit(float partialTick, CallbackInfoReturnable<Float> callback) {
        Entity dinosaur = (Entity) (Object) this;
        if (dinosaur.level().isClientSide && HarnessEquipHandler.isTremorsaurus(dinosaur)
                && HarnessSeatedCollision.hasPose(dinosaur)) {
            callback.setReturnValue(HarnessSeatedCollision.sample(dinosaur).at(partialTick).sit());
        }
    }
}
