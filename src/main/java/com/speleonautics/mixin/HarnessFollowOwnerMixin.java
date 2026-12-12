package com.speleonautics.mixin;

import com.speleonautics.compat.harness.HarnessFollowNavigation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FollowOwnerGoal.class, remap = false)
public abstract class HarnessFollowOwnerMixin {
    @Shadow @Final private TamableAnimal tamable;
    @Shadow @Final private double speedModifier;
    @Shadow @Final private float stopDistance;
    @Shadow private LivingEntity owner;
    @Unique private HarnessFollowNavigation speleonautics$follow;

    @Inject(method = "canUse", at = @At("HEAD"), cancellable = true)
    private void speleonautics$holdPositionForOwnerOnDeck(CallbackInfoReturnable<Boolean> callback) {
        var deck = HarnessFollowNavigation.deck(tamable);
        if (deck == null) {
            return;
        }
        LivingEntity currentOwner = tamable.getOwner();
        if (tamable.isVehicle()) {
            callback.setReturnValue(false);
        } else if (currentOwner != null && !tamable.unableToMoveToOwner()
                && HarnessFollowNavigation.ownerOnDeck(tamable, currentOwner, deck)) {
            owner = currentOwner;
            callback.setReturnValue(true);
        }
    }

    @Inject(method = "canContinueToUse", at = @At("HEAD"), cancellable = true)
    private void speleonautics$continueWhileWaitingForRoute(CallbackInfoReturnable<Boolean> callback) {
        var deck = HarnessFollowNavigation.deck(tamable);
        if (deck != null) {
            callback.setReturnValue(owner != null && owner.isAlive() && owner.level() == tamable.level()
                    && !tamable.isVehicle() && !tamable.unableToMoveToOwner()
                    && (HarnessFollowNavigation.ownerOnDeck(tamable, owner, deck)
                            || tamable.distanceToSqr(owner) > stopDistance * stopDistance));
        }
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void speleonautics$followWithDeck(CallbackInfo callback) {
        var deck = HarnessFollowNavigation.deck(tamable);
        if (deck == null || owner == null || tamable.isVehicle()) {
            return;
        }
        if (speleonautics$follow == null) {
            speleonautics$follow = new HarnessFollowNavigation();
        }
        speleonautics$follow.tick(tamable, owner, deck, speedModifier);
        callback.cancel();
    }

    @Inject(method = "stop", at = @At("HEAD"))
    private void speleonautics$clearFollowRoute(CallbackInfo callback) {
        speleonautics$follow = null;
    }
}
