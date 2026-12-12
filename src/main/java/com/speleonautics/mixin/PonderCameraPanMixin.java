package com.speleonautics.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.speleonautics.ponder.PonderCameraPan;
import net.createmod.ponder.foundation.PonderScene;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = PonderScene.SceneTransform.class, remap = false)
abstract class PonderCameraPanMixin implements PonderCameraPan {
    @Shadow private Matrix4f cachedMat;
    @Unique private Vec3 speleonautics$previousPan = Vec3.ZERO;
    @Unique private Vec3 speleonautics$pan = Vec3.ZERO;

    @Override
    public void speleonautics$setPan(Vec3 offset) {
        speleonautics$pan = offset;
        cachedMat = null;
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void speleonautics$advancePan(CallbackInfo callback) {
        speleonautics$previousPan = speleonautics$pan;
    }

    @ModifyReturnValue(method = "apply(Lcom/mojang/blaze3d/vertex/PoseStack;F)Lcom/mojang/blaze3d/vertex/PoseStack;",
            at = @At("RETURN"))
    private PoseStack speleonautics$panView(PoseStack pose, @Local(argsOnly = true) float partialTick) {
        if (speleonautics$pan != Vec3.ZERO || speleonautics$previousPan != Vec3.ZERO) {
            Vec3 offset = speleonautics$previousPan.lerp(speleonautics$pan, partialTick);
            pose.translate(-offset.x, -offset.y, -offset.z);
        }
        return pose;
    }

    @ModifyReturnValue(method = "screenToScene", at = @At("RETURN"))
    private Vec3 speleonautics$panPicking(Vec3 position, @Local(argsOnly = true) float partialTick) {
        // Pointing at blocks and the render-view entity use the inverse of the same transform.
        return position.add(speleonautics$previousPan.lerp(speleonautics$pan, partialTick));
    }
}
