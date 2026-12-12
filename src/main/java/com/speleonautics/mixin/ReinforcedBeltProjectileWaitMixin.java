package com.speleonautics.mixin;

import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.BeltPart;
import com.simibubi.create.content.schematics.cannon.LaunchedItem;
import com.speleonautics.belt.ReinforcedBelts;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = LaunchedItem.class, remap = false)
abstract class ReinforcedBeltProjectileWaitMixin {
    @Inject(method = "update", at = @At("HEAD"), cancellable = true)
    private void speleonautics$waitForBeltDestination(Level level, CallbackInfoReturnable<Boolean> callback) {
        if (level.isClientSide || !((Object) this instanceof LaunchedItem.ForBelt belt) || belt.ticksRemaining > 0
                || belt.length < 2 || !(belt.state.getBlock() instanceof BeltBlock)) {
            return;
        }
        boolean reinforced = ReinforcedBelts.isReinforced(belt.state);
        BlockPos step = BeltBlock.nextSegmentPosition(belt.state, BlockPos.ZERO,
                belt.state.getValue(BeltBlock.PART) == BeltPart.START);
        if (step == null || !ReinforcedBelts.routeLoaded(level, belt.target,
                ReinforcedBelts.offset(belt.target, step, belt.length - 1))) {
            callback.setReturnValue(false);
            return;
        }
        for (int i = 0; i < belt.length; i++) {
            BlockPos pos = ReinforcedBelts.offset(belt.target, step, i);
            BlockState state = level.getBlockState(pos);
            if ((state.getBlock() instanceof BeltBlock && ReinforcedBelts.isReinforced(state) != reinforced)
                    || (reinforced && state.getDestroySpeed(level, pos) == -1)) {
                callback.setReturnValue(false);
                return;
            }
        }
    }
}
