package com.speleonautics.mixin;

import com.speleonautics.compat.harness.HarnessContraptionCamera;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Minecraft.class, remap = false)
public abstract class HarnessCameraPerspectiveMixin {
    @Inject(method = "handleKeybinds", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/CameraType;cycle()Lnet/minecraft/client/CameraType;"))
    private void speleonautics$beginPerspectiveCycle(CallbackInfo callback) {
        HarnessContraptionCamera.beginPerspectiveCycle((Minecraft) (Object) this);
    }

    @Inject(method = "handleKeybinds", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/CameraType;isFirstPerson()Z", ordinal = 0))
    private void speleonautics$endPerspectiveCycle(CallbackInfo callback) {
        HarnessContraptionCamera.endPerspectiveCycle((Minecraft) (Object) this);
    }
}
