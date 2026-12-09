package com.speleonautics.incubator;

import static com.speleonautics.incubator.IncubatorPanelBlock.ACCESS;
import static com.speleonautics.incubator.IncubatorPanelBlock.FACING;
import static com.speleonautics.incubator.IncubatorPanelBlock.OPEN;
import static com.speleonautics.incubator.IncubatorPanelBlock.POWERED;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

final class IncubatorDoors {
    // Use client-only notification for group writes to avoid reentrant redstone recalculation between panels.
    static void redstone(Level level, BlockPos pos, BlockState state) {
        List<BlockPos> group = group(level, pos, state.getValue(FACING));
        boolean powered = group.stream().anyMatch(level::hasNeighborSignal);
        boolean wasPowered = group.stream().anyMatch(member -> level.getBlockState(member).getValue(POWERED));
        if (powered != wasPowered) update(level, pos, group, powered, powered);
    }

    static void manual(Level level, BlockPos pos, BlockState state) {
        List<BlockPos> group = group(level, pos, state.getValue(FACING));
        boolean powered = group.stream().anyMatch(level::hasNeighborSignal);
        update(level, pos, group, powered || !state.getValue(OPEN), powered);
    }

    static void configured(Level level, BlockPos pos, BlockState state) {
        List<BlockPos> group = group(level, pos, state.getValue(FACING));
        boolean powered = group.stream().anyMatch(level::hasNeighborSignal);
        boolean open = powered || group.stream().anyMatch(member -> level.getBlockState(member).getValue(OPEN));
        update(level, pos, group, open, powered);
    }

    private static void update(Level level, BlockPos soundPos, List<BlockPos> group, boolean open, boolean powered) {
        boolean moved = false;
        for (BlockPos pos : group) {
            BlockState state = level.getBlockState(pos);
            moved |= state.getValue(OPEN) != open;
            level.setBlock(pos, state.setValue(OPEN, open).setValue(POWERED, powered), Block.UPDATE_CLIENTS);
        }
        if (moved) level.playSound(null, soundPos,
                open ? SoundEvents.COPPER_DOOR_OPEN : SoundEvents.COPPER_DOOR_CLOSE, SoundSource.BLOCKS, 0.6F, 1);
    }

    private static List<BlockPos> group(Level level, BlockPos pos, Direction facing) {
        List<BlockPos> group = new ArrayList<>(6);
        group.add(pos);
        if (facing.getAxis().isVertical()) return group;
        RotatingNestBlockEntity nest = IncubatorStructure.wallController(level, pos, facing);
        for (int index = 0; index < group.size(); index++) {
            BlockPos member = group.get(index);
            for (Direction side : List.of(Direction.UP, Direction.DOWN, facing.getClockWise(), facing.getCounterClockWise())) {
                BlockPos next = member.relative(side);
                if (nest == null ? (side.getAxis().isHorizontal() || Math.abs(next.getY() - pos.getY()) > 1)
                        : !nest.hasWallAt(next, facing)) continue;
                if (group.contains(next) || !level.hasChunkAt(next)) continue;
                BlockState state = level.getBlockState(next);
                if (state.is(IncubatorContent.PANEL.get()) && state.getValue(ACCESS) && state.getValue(FACING) == facing) {
                    group.add(next);
                }
            }
        }
        return group;
    }

    private IncubatorDoors() {}
}
