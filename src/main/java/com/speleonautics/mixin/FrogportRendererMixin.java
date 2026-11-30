package com.speleonautics.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.logistics.packagePort.frogport.FrogportBlockEntity;
import com.simibubi.create.content.logistics.packagePort.frogport.FrogportRenderer;
import com.speleonautics.compat.subterranodon.FrogportCatchRendering;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(value = FrogportRenderer.class, remap = false)
public abstract class FrogportRendererMixin {
    @WrapMethod(method = "renderSafe(Lcom/simibubi/create/content/logistics/packagePort/frogport/FrogportBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V")
    private void speleonautics$renderCatch(FrogportBlockEntity frogport, float partialTick, PoseStack poses,
            MultiBufferSource buffers, int light, int overlay, Operation<Void> original) {
        FrogportCatchRendering.render(frogport, partialTick, () -> original.call(frogport, partialTick, poses, buffers, light, overlay));
    }

    @ModifyArgs(method = "renderSafe(Lcom/simibubi/create/content/logistics/packagePort/frogport/FrogportBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V",
            at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/logistics/packagePort/frogport/FrogportRenderer;renderPackage(Lcom/simibubi/create/content/logistics/packagePort/frogport/FrogportBlockEntity;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IILnet/minecraft/world/phys/Vec3;FF)V"))
    private void speleonautics$holdBoxUntilCaught(Args args) {
        FrogportCatchRendering.holdBoxUntilCaught(args.get(0), args, 5);
    }
}
