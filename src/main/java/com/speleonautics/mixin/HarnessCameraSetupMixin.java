package com.speleonautics.mixin;

import com.speleonautics.compat.harness.HarnessContraptionCamera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GameRenderer.class, remap = false)
public abstract class HarnessCameraSetupMixin {
    private static final String CAMERA_SETUP = "Lnet/minecraft/client/Camera;setup("
            + "Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/world/entity/Entity;ZZF)V";

    @Inject(method = "renderLevel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/CameraType;isFirstPerson()Z", ordinal = 0))
    private void speleonautics$beginCameraSetup(DeltaTracker deltaTracker, CallbackInfo callback) {
        // Register the deck while Minecraft computes the camera flags. Sable checks for it just before Camera.setup.
        HarnessContraptionCamera.beginCameraSetup(Minecraft.getInstance());
    }

    @Inject(method = "renderLevel", at = @At(value = "INVOKE", target = CAMERA_SETUP, shift = At.Shift.AFTER))
    private void speleonautics$endCameraSetup(DeltaTracker deltaTracker, CallbackInfo callback) {
        HarnessContraptionCamera.endCameraSetup();
    }
}
