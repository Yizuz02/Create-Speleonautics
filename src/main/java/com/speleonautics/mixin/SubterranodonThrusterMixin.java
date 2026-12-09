package com.speleonautics.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.speleonautics.compat.subterranodon.ThrusterFlight;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.github.alexmodguy.alexscaves.server.entity.living.SubterranodonEntity", remap = false)
public abstract class SubterranodonThrusterMixin implements ThrusterFlight.PoweredAscent {
    @Shadow private int controlUpTicks;
    @Shadow private int controlDownTicks;
    @Shadow public abstract boolean isFlying();
    @Shadow public abstract void setFlying(boolean flying);
    @Unique private ThrusterFlight.Output speleonautics$thrust = ThrusterFlight.Output.OFF;
    @Unique private long speleonautics$lastPoweredAscent = Long.MIN_VALUE;

    @Override
    public boolean speleonautics$isPoweredAscent(Player rider) {
        TamableAnimal bird = (TamableAnimal) (Object) this;
        return bird.getControllingPassenger() == rider && bird.isOwnedBy(rider)
                && speleonautics$lastPoweredAscent >= bird.level().getGameTime() - 1;
    }

    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lcom/github/alexmodguy/alexscaves/server/CommonProxy;isKeyDown(I)Z"))
    private boolean speleonautics$useFuelInsteadOfFlapping(boolean jump) {
        return jump && !ThrusterFlight.hasAscentFuel((TamableAnimal) (Object) this);
    }

    @Inject(method = "onKeyPacket", at = @At("HEAD"), cancellable = true)
    private void speleonautics$skipStaminaCharge(Entity sender, int key, CallbackInfo ci) {
        TamableAnimal bird = (TamableAnimal) (Object) this;
        if (key == 0 && sender == bird.getControllingPassenger() && ThrusterFlight.hasAscentFuel(bird)) {
            ci.cancel();
        }
    }

    @Inject(method = "getRiddenInput", at = @At("RETURN"), cancellable = true)
    private void speleonautics$applyThrust(Player rider, Vec3 movement, CallbackInfoReturnable<Vec3> cir) {
        TamableAnimal bird = (TamableAnimal) (Object) this;
        var thrust = ThrusterFlight.apply(bird, rider, this.controlDownTicks > 0, isFlying());
        this.speleonautics$thrust = thrust;
        if (thrust.ascend()) {
            if (!bird.level().isClientSide) {
                this.speleonautics$lastPoweredAscent = bird.level().getGameTime();
            }
            this.controlUpTicks = 0;
            if (!isFlying()) {
                setFlying(true);
            }
            if (bird.isControlledByLocalInstance()) {
                Vec3 velocity = bird.getDeltaMovement();
                bird.setDeltaMovement(velocity.x, Math.max(velocity.y, thrust.ascentSpeed()), velocity.z);
                bird.resetFallDistance();
            }
            Vec3 input = cir.getReturnValue();
            cir.setReturnValue(new Vec3(input.x, 0, input.z));
        }
    }

    @Inject(method = "getRiddenSpeed", at = @At("RETURN"), cancellable = true)
    private void speleonautics$boostSpeed(Player rider, CallbackInfoReturnable<Float> cir) {
        if (this.speleonautics$thrust.active()) {
            cir.setReturnValue(cir.getReturnValue() * this.speleonautics$thrust.speedMultiplier());
        }
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void speleonautics$resetThrust(CallbackInfo ci) {
        this.speleonautics$thrust = ThrusterFlight.Output.OFF;
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void speleonautics$stopInactiveThruster(CallbackInfo ci) {
        TamableAnimal bird = (TamableAnimal) (Object) this;
        if (!bird.level().isClientSide && !this.speleonautics$thrust.active()) {
            ThrusterFlight.stop(bird);
        }
    }
}
