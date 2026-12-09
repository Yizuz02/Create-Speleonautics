package com.speleonautics.mixin;

import com.speleonautics.incubator.IncubatorContent;
import com.speleonautics.incubator.IncubatorStructure;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.github.alexmodguy.alexscaves.server.block.DinosaurEggBlock", remap = false)
abstract class IncubatorEggRandomTickMixin {
    @Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
    private void speleonautics$reserveMechanicalEggs(BlockState state, ServerLevel level, BlockPos pos,
            RandomSource random, CallbackInfo callback) {
        if (IncubatorStructure.isViableEgg(state) && level.getBlockState(pos.below()).is(IncubatorContent.NEST.get())) {
            callback.cancel();
        }
    }
}
