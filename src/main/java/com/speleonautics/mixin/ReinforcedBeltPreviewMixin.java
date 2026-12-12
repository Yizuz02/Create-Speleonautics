package com.speleonautics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.kinetics.belt.item.BeltConnectorHandler;
import com.speleonautics.belt.ReinforcedBeltConfig;
import com.speleonautics.belt.ReinforcedBelts;
import com.tterrag.registrate.util.entry.ItemEntry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BeltConnectorHandler.class, remap = false)
abstract class ReinforcedBeltPreviewMixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lcom/tterrag/registrate/util/entry/ItemEntry;isIn(Lnet/minecraft/world/item/ItemStack;)Z"))
    private static boolean speleonautics$previewReinforcedConnector(ItemEntry<?> entry, ItemStack stack,
            Operation<Boolean> original) {
        return ReinforcedBelts.isReinforcedConnector(stack) || original.call(entry, stack);
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;closerThan(Lnet/minecraft/core/Vec3i;D)Z"))
    private static boolean speleonautics$useSegmentLimit(BlockPos end, Vec3i first, double distance,
            Operation<Boolean> original, @Local ItemStack stack) {
        return ReinforcedBelts.isReinforcedConnector(stack)
                ? ReinforcedBelts.segmentCount(new BlockPos(first), end) <= ReinforcedBeltConfig.maxLength()
                : original.call(end, first, distance);
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/kinetics/belt/item/BeltConnectorItem;canConnect(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;)Z"))
    private static boolean speleonautics$checkReinforcedRoute(Level level, BlockPos first, BlockPos end,
            Operation<Boolean> original, @Local ItemStack stack) {
        return ReinforcedBelts.isReinforcedConnector(stack)
                ? ReinforcedBelts.connectionIssue(level, first, end) == null
                : original.call(level, first, end);
    }
}
