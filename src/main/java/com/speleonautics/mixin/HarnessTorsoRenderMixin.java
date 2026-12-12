package com.speleonautics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.speleonautics.compat.harness.HarnessTorsoRenderer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = LivingEntityRenderer.class, remap = false)
public abstract class HarnessTorsoRenderMixin {
    @WrapOperation(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V"))
    private <T extends Entity> void speleonautics$alignHarnessTorso(EntityModel<T> model, T entity, float limbSwing,
            float limbSpeed, float age, float headYaw, float headPitch, Operation<Void> original,
            @Local(argsOnly = true, ordinal = 1) float partialTick) {
        original.call(model, entity, limbSwing, limbSpeed, age, headYaw, headPitch);
        HarnessTorsoRenderer.afterSetup(model, entity, partialTick);
    }
}
