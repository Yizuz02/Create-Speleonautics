package com.speleonautics.mixin;

import com.speleonautics.compat.harness.HarnessSubLevelManager;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = LivingEntity.class, remap = false)
public abstract class HarnessRiddenMovementMixin {
    @Inject(method = "travelRidden", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;tickRidden(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/phys/Vec3;)V",
            shift = At.Shift.AFTER))
    private void speleonautics$checkRiderTurn(Player player, Vec3 movement, CallbackInfo callback) {
        HarnessSubLevelManager.predictRiddenTurn((LivingEntity) (Object) this, player);
    }
}
