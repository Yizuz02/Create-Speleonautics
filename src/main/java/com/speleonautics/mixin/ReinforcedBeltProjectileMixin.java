package com.speleonautics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.schematics.cannon.LaunchedItem;
import com.speleonautics.belt.ReinforcedBelts;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = LaunchedItem.ForBelt.class, remap = false)
abstract class ReinforcedBeltProjectileMixin {
    @WrapOperation(method = "place", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/kinetics/belt/item/BeltConnectorItem;createBelts(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;)V"))
    private void speleonautics$recreateBeltTier(Level level, BlockPos start, BlockPos end, Operation<Void> original) {
        LaunchedItem.ForBelt belt = (LaunchedItem.ForBelt) (Object) this;
        if (ReinforcedBelts.isReinforced(belt.state)) {
            ReinforcedBelts.withReinforcedRoute(level, start, end, () -> original.call(level, start, end));
        } else {
            original.call(level, start, end);
        }
    }
}
