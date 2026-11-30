package com.speleonautics.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.simibubi.create.content.logistics.packagePort.frogport.FrogportBlockEntity;
import com.simibubi.create.content.logistics.packagePort.frogport.FrogportVisual;
import com.speleonautics.compat.subterranodon.FrogportCatchRendering;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.visual.AbstractBlockEntityVisual;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(value = FrogportVisual.class, remap = false)
public abstract class FrogportVisualMixin extends AbstractBlockEntityVisual<FrogportBlockEntity> {
    protected FrogportVisualMixin(VisualizationContext context, FrogportBlockEntity frogport, float partialTick) {
        super(context, frogport, partialTick);
    }

    @WrapMethod(method = "animate(F)V")
    private void speleonautics$renderCatch(float partialTick, Operation<Void> original) {
        FrogportCatchRendering.render(this.blockEntity, partialTick, () -> original.call(partialTick));
    }

    @ModifyArgs(method = "animate(F)V",
            at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/logistics/packagePort/frogport/FrogportVisual;renderPackage(Lnet/minecraft/world/phys/Vec3;FF)V"))
    private void speleonautics$holdBoxUntilCaught(Args args) {
        FrogportCatchRendering.holdBoxUntilCaught(this.blockEntity, args, 0);
    }
}
