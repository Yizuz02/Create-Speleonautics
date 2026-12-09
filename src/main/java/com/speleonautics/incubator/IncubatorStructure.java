package com.speleonautics.incubator;

import static com.speleonautics.incubator.IncubatorPanelBlock.ACCESS;
import static com.speleonautics.incubator.IncubatorPanelBlock.FACING;
import static com.speleonautics.incubator.IncubatorPanelBlock.OPEN;

import dev.ryanhcode.sable.Sable;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public final class IncubatorStructure {
    static final int WALL_OFFSET = 2;
    private static final Direction[] WALLS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    enum Problem {
        NONE, UNLOADED, MOVING_STRUCTURE, FLOOR, ROOF, WALL, FAN_MISSING, FAN_EXTRA, FAN_FACING,
        DOOR_MISSING, OBSTRUCTED, OVERLAP, WALL_FACING
    }

    record Layout(Problem problem, BlockPos problemPos, BlockPos fan, boolean sealed) {
        boolean formed() {
            return problem == Problem.NONE;
        }

        Layout(Problem problem, BlockPos pos) {
            this(problem, pos, null, false);
        }
    }

    private record Change(BlockPos pos, BlockState state) {}

    static BlockPos wallPos(BlockPos center, Direction outside, int height, int column) {
        return center.above(height).relative(outside, WALL_OFFSET).relative(outside.getClockWise(), column);
    }

    static boolean isWallPosition(BlockPos center, BlockPos pos, Direction outside) {
        if (!outside.getAxis().isHorizontal()) return false;
        int height = pos.getY() - center.getY();
        int x = pos.getX() - center.getX();
        int z = pos.getZ() - center.getZ();
        return height >= 1 && height <= 2
                && x * outside.getStepX() + z * outside.getStepZ() == WALL_OFFSET
                && Math.abs(x * outside.getStepZ() - z * outside.getStepX()) <= 1;
    }

    static boolean loaded(ServerLevel level, BlockPos center) {
        // Each wall crosses the same X/Z chunk columns at both heights. This also covers the fan slot.
        for (int dx = -1; dx <= 1; dx += 2) {
            for (int dz = -1; dz <= 1; dz += 2) {
                if (!level.shouldTickBlocksAt(center.offset(dx, 0, dz))) return false;
            }
        }
        for (Direction outside : WALLS) {
            for (int column = -1; column <= 1; column++) {
                if (!level.shouldTickBlocksAt(wallPos(center, outside, 0, column))) return false;
            }
        }
        return true;
    }

    static Layout validate(ServerLevel level, BlockPos center) {
        if (Sable.HELPER.getContaining(level, center) != null) return new Layout(Problem.MOVING_STRUCTURE, center);
        if (!loaded(level, center)) return new Layout(Problem.UNLOADED, center);

        List<Change> updates = new ArrayList<>();
        Layout layout = scan(level, center, updates);
        if (!layout.formed()) return layout;
        for (int dy = -3; dy <= 0; dy++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dx = -2; dx <= 2; dx++) {
                    if (dy == 0 && (dz > 0 || (dz == 0 && dx >= 0))) continue;
                    BlockPos other = center.offset(dx, dy, dz);
                    if (level.hasChunkAt(other) && level.getBlockState(other).is(IncubatorContent.NEST.get())
                            && loaded(level, other) && scan(level, other, null).formed()) {
                        return new Layout(Problem.OVERLAP, other);
                    }
                }
            }
        }
        for (Change update : updates) level.setBlock(update.pos, update.state, Block.UPDATE_ALL);
        return layout;
    }

    private static Layout scan(BlockGetter level, BlockPos center, List<Change> updates) {
        for (int y = 0; y <= 3; y++) {
            for (int z = -1; z <= 1; z++) {
                for (int x = -1; x <= 1; x++) {
                    BlockPos pos = center.offset(x, y, z);
                    BlockState state = level.getBlockState(pos);
                    if (y == 0 || y == 3) {
                        if (y == 0 && x == 0 && z == 0) continue;
                        if (!(state.getBlock() instanceof IncubatorCasingBlock)) {
                            return new Layout(y == 0 ? Problem.FLOOR : Problem.ROOF, pos);
                        }
                        if (updates != null) {
                            BlockState fitted = state.setValue(IncubatorCasingBlock.ROOF, y == 3);
                            if (fitted != state) updates.add(new Change(pos, fitted));
                        }
                    } else if (!state.isAir() && !(y == 1 && x == 0 && z == 0 && isEgg(state))) {
                        return new Layout(Problem.OBSTRUCTED, pos);
                    }
                }
            }
        }

        BlockPos fan = null;
        boolean door = false;
        boolean sealed = true;
        for (Direction outside : WALLS) {
            Direction inward = outside.getOpposite();
            for (int y = 1; y <= 2; y++) {
                for (int column = -1; column <= 1; column++) {
                    BlockPos pos = wallPos(center, outside, y, column);
                    BlockState state = level.getBlockState(pos);
                    if (state.getBlock() instanceof HumidityFanBlock) {
                        if (HumidityFanBlock.outlet(state) != inward) return new Layout(Problem.FAN_FACING, pos);
                        if (fan != null) return new Layout(Problem.FAN_EXTRA, pos);
                        fan = pos;
                        continue;
                    }
                    if (!(state.getBlock() instanceof IncubatorPanelBlock)) return new Layout(Problem.WALL, pos);
                    // Create's facing points away from its thin collision slab.
                    if (state.getValue(FACING) != outside) return new Layout(Problem.WALL_FACING, pos);
                    if (state.getValue(ACCESS)) {
                        door = true;
                        sealed &= !state.getValue(OPEN);
                    }
                }
            }
        }
        if (fan == null) return new Layout(Problem.FAN_MISSING, center);
        if (!door) return new Layout(Problem.DOOR_MISSING, center);
        return new Layout(Problem.NONE, center, fan, sealed);
    }

    public static boolean isEgg(BlockState state) {
        return state.getBlock() instanceof CookedEggBlock || Species.ofEgg(state) != null;
    }

    public static boolean isViableEgg(BlockState state) {
        return Species.ofEgg(state) != null;
    }

    public static void blockChanged(Level level, BlockPos pos, BlockState oldState, BlockState newState, boolean moving) {
        if (level.isClientSide) return;
        if (level.getBlockEntity(pos.below()) instanceof RotatingNestBlockEntity nest) {
            if ((!moving || !oldState.isAir())
                    && (oldState.getBlock() != newState.getBlock() || Species.count(oldState) != Species.count(newState))) {
                nest.batchChanged();
            }
            nest.structureChanged();
        }
        if (oldState.getBlock() instanceof RotatingNestBlock || newState.getBlock() instanceof RotatingNestBlock) {
            for (int y = -3; y <= 3; y++) {
                for (int z = -2; z <= 2; z++) {
                    for (int x = -2; x <= 2; x++) {
                        markDirty(level, pos.offset(x, y, z));
                    }
                }
            }
        }
        if (oldState.getBlock() instanceof IncubatorCasingBlock || newState.getBlock() instanceof IncubatorCasingBlock) {
            for (int z = -1; z <= 1; z++) {
                for (int x = -1; x <= 1; x++) {
                    markDirty(level, pos.offset(x, 0, z));
                    markDirty(level, pos.offset(x, -3, z));
                }
            }
        }
        boolean fanChanged = oldState.getBlock() instanceof HumidityFanBlock || newState.getBlock() instanceof HumidityFanBlock;
        if (fanChanged) level.invalidateCapabilities(pos);
        if (fanChanged || oldState.getBlock() instanceof IncubatorPanelBlock || newState.getBlock() instanceof IncubatorPanelBlock) {
            for (Direction outside : WALLS) {
                for (int column = -1; column <= 1; column++) {
                    BlockPos base = pos.relative(outside.getOpposite(), WALL_OFFSET).relative(outside.getClockWise(), column);
                    markDirty(level, base.below());
                    markDirty(level, base.below(2));
                }
            }
        }
        if (oldState.isAir() != newState.isAir()) {
            for (int z = -1; z <= 1; z++) {
                for (int x = -1; x <= 1; x++) {
                    markDirty(level, pos.offset(x, -1, z));
                    markDirty(level, pos.offset(x, -2, z));
                }
            }
        }
    }

    private static void markDirty(Level level, BlockPos pos) {
        if (level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof RotatingNestBlockEntity nest) {
            nest.structureChanged();
        }
    }

    static RotatingNestBlockEntity casingController(Level level, BlockPos casing) {
        // A casing can be three blocks above a nest (roof) or level with it (floor).
        for (int dy = -3; dy <= 0; dy += 3) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    BlockPos center = casing.offset(dx, dy, dz);
                    if (level.hasChunkAt(center) && level.getBlockEntity(center) instanceof RotatingNestBlockEntity nest
                            && nest.isFormed()) return nest;
                }
            }
        }
        return null;
    }

    static RotatingNestBlockEntity wallController(Level level, BlockPos panel, Direction outside) {
        if (!outside.getAxis().isHorizontal()) return null;
        for (int y = 1; y <= 2; y++) {
            for (int column = -1; column <= 1; column++) {
                BlockPos center = panel.below(y).relative(outside.getOpposite(), WALL_OFFSET).relative(outside.getClockWise(), column);
                if (level.hasChunkAt(center) && level.getBlockEntity(center) instanceof RotatingNestBlockEntity nest
                        && nest.hasWallAt(panel, outside)) return nest;
            }
        }
        return null;
    }

    static RotatingNestBlockEntity fanController(Level level, BlockPos fan, Direction outlet) {
        var nest = wallController(level, fan, outlet.getOpposite());
        return nest != null && nest.controlsFan(fan) ? nest : null;
    }

    static RotatingNestBlockEntity panelController(Level level, BlockPos pos, BlockState state) {
        return state.is(IncubatorContent.PANEL.get()) ? wallController(level, pos, state.getValue(FACING)) : null;
    }

    private IncubatorStructure() {}
}
