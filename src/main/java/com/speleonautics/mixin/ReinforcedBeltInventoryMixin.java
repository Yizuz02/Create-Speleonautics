package com.speleonautics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.transport.BeltInventory;
import com.speleonautics.belt.ReinforcedBelts;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = BeltInventory.class, remap = false)
abstract class ReinforcedBeltInventoryMixin {
    @Shadow @Final private BeltBlockEntity belt;

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/kinetics/belt/BeltBlockEntity;getSpeed()F"))
    private float speleonautics$pauseTransportWhenChunksUnload(BeltBlockEntity controller, Operation<Float> original) {
        return ReinforcedBelts.routeAvailable(controller) ? original.call(controller) : 0;
    }

    @Inject(method = "canInsertAtFromSide", at = @At("HEAD"), cancellable = true)
    private void speleonautics$pauseLoadingWhenChunksUnload(int segment, Direction side,
            CallbackInfoReturnable<Boolean> callback) {
        if (!ReinforcedBelts.routeAvailable(belt)) {
            callback.setReturnValue(false);
        }
    }
}
