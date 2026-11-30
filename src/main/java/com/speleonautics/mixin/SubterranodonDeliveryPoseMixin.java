package com.speleonautics.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.speleonautics.compat.subterranodon.PackageDeliveryAnimation;
import com.speleonautics.entities.ModAttachments;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = LivingEntityRenderer.class, remap = false)
public abstract class SubterranodonDeliveryPoseMixin {
    @Inject(method = "setupRotations", at = @At("RETURN"))
    private void speleonautics$dipOnRelease(LivingEntity bird, PoseStack poses, float bob, float yaw,
            float partialTick, float scale, CallbackInfo ci) {
        if (bird.hasData(ModAttachments.PACKAGE_DELIVERY)) {
            float elapsed = bird.getData(ModAttachments.PACKAGE_DELIVERY).elapsed(bird.level().getGameTime(), partialTick);
            if (elapsed >= 0 && elapsed < PackageDeliveryAnimation.DURATION) {
                float dip = (float) Math.sin(Math.PI * elapsed / PackageDeliveryAnimation.DURATION);
                poses.mulPose(Axis.XP.rotationDegrees(-11 * dip));
            }
        }
    }
}
