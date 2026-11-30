package com.speleonautics.mixin;

import com.speleonautics.compat.harness.HarnessDismount;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = LivingEntity.class, remap = false)
public abstract class HarnessDismountMixin {
    @Redirect(method = "dismountVehicle", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;getDismountLocationForPassenger(Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 speleonautics$chooseHarnessLanding(Entity vehicle, LivingEntity passenger) {
        Vec3 deckLanding = HarnessDismount.findDeckLanding(vehicle, passenger);
        return deckLanding != null ? deckLanding : vehicle.getDismountLocationForPassenger(passenger);
    }
}
