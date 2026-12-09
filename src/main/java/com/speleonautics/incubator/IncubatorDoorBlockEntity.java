package com.speleonautics.incubator;

import net.createmod.catnip.animation.LerpedFloat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import static com.speleonautics.incubator.IncubatorPanelBlock.ACCESS;
import static com.speleonautics.incubator.IncubatorPanelBlock.FACING;
import static com.speleonautics.incubator.IncubatorPanelBlock.OPEN;

public final class IncubatorDoorBlockEntity extends BlockEntity {
    private static final int FOLD_TICKS = 10;
    private LerpedFloat animation;

    IncubatorDoorBlockEntity(BlockPos pos, BlockState state) {
        super(IncubatorContent.DOOR_ENTITY.get(), pos, state);
    }

    @Override
    public boolean isValidBlockState(BlockState state) {
        return super.isValidBlockState(state) && state.getValue(ACCESS);
    }

    static void tick(Level level, BlockPos pos, BlockState state, IncubatorDoorBlockEntity door) {
        // Ponder supplies the live scene state through its level when a panel changes pose.
        BlockState current = level.getBlockState(pos);
        if (!door.isValidBlockState(current)) return;
        float target = current.getValue(OPEN) ? 1 : 0;
        if (door.animation == null) {
            door.animation = LerpedFloat.linear().startWithValue(target);
        } else if (door.animation.getChaseTarget() != target) {
            door.animation.chaseTimed(target, FOLD_TICKS);
        }
        door.animation.tickChaser();
    }

    public float openProgress(float partialTick) {
        if (animation == null) {
            animation = LerpedFloat.linear().startWithValue(getBlockState().getValue(OPEN) ? 1 : 0);
        }
        return animation.getValue(partialTick);
    }

    public static boolean foldsDown(BlockGetter level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(FACING);
        if (facing.getAxis().isVertical()) return false;
        BlockState upper = level.getBlockState(pos.above());
        BlockState lower = level.getBlockState(pos.below());
        return isMatchingAccess(state, upper) && !isMatchingAccess(state, lower);
    }

    private static boolean isMatchingAccess(BlockState state, BlockState adjacent) {
        return adjacent.is(state.getBlock()) && adjacent.getValue(ACCESS)
                && adjacent.getValue(FACING) == state.getValue(FACING);
    }
}
