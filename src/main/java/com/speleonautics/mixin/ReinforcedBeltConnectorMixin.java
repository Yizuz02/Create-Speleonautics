package com.speleonautics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem;
import com.speleonautics.belt.ReinforcedBelts;
import com.tterrag.registrate.util.entry.BlockEntry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BeltConnectorItem.class, remap = false)
abstract class ReinforcedBeltConnectorMixin {
    @WrapOperation(method = "createBelts", at = @At(value = "INVOKE",
            target = "Lcom/tterrag/registrate/util/entry/BlockEntry;getDefaultState()Lnet/minecraft/world/level/block/state/BlockState;"))
    private static BlockState speleonautics$reinforceNewSegments(BlockEntry<?> entry, Operation<BlockState> original,
            @Local(argsOnly = true) Level level, @Local(argsOnly = true, ordinal = 0) BlockPos start,
            @Local(argsOnly = true, ordinal = 1) BlockPos end) {
        BlockState state = original.call(entry);
        return ReinforcedBelts.isReinforcedRoute(level, start, end) ? state.setValue(ReinforcedBelts.REINFORCED, true) : state;
    }
}
