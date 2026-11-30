package com.speleonautics.mixin;

import com.speleonautics.compat.harness.HarnessSubLevelManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = LevelChunk.class, remap = false)
public abstract class HarnessPanelBoundsMixin {
    @Inject(method = "setBlockState", at = @At("HEAD"), cancellable = true)
    private void speleonautics$checkHarnessBounds(BlockPos pos, BlockState state, boolean moving,
            CallbackInfoReturnable<BlockState> callback) {
        LevelChunk chunk = (LevelChunk) (Object) this;
        if (!(chunk.getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }
        BlockState oldState = chunk.getBlockState(pos);
        if (!HarnessSubLevelManager.allowBlockChange(serverLevel, pos, oldState, state)) {
            callback.setReturnValue(null);
        }
    }
}
