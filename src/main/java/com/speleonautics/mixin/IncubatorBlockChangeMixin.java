package com.speleonautics.mixin;

import com.speleonautics.incubator.IncubatorStructure;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = LevelChunk.class, remap = false)
abstract class IncubatorBlockChangeMixin {
    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void speleonautics$trackIncubatorChanges(BlockPos pos, BlockState state, boolean moving,
            CallbackInfoReturnable<BlockState> callback) {
        BlockState previous = callback.getReturnValue();
        if (previous != null && previous != state) {
            IncubatorStructure.blockChanged(((LevelChunk) (Object) this).getLevel(), pos, previous, state, moving);
        }
    }
}
