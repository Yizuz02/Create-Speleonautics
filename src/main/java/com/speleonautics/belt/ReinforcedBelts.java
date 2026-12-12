package com.speleonautics.belt;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltHelper;
import com.simibubi.create.content.kinetics.belt.BeltPart;
import com.simibubi.create.content.kinetics.simpleRelays.ShaftBlock;
import com.simibubi.create.foundation.block.ProperWaterloggedBlock;
import com.speleonautics.items.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public final class ReinforcedBelts {
    public static final BooleanProperty REINFORCED = BooleanProperty.create("speleonautics_reinforced");
    private static final ThreadLocal<Route> REINFORCED_ROUTE = new ThreadLocal<>();

    private ReinforcedBelts() {}

    public static boolean isReinforced(BlockState state) {
        return state.getOptionalValue(REINFORCED).orElse(false);
    }

    public static boolean isReinforcedConnector(ItemStack stack) {
        return stack.getItem() instanceof ReinforcedBeltConnectorItem;
    }

    public static ItemStack connector() {
        return ModItems.REINFORCED_BELT_CONNECTOR.get().getDefaultInstance();
    }

    public static boolean isConnector(ItemStack stack) {
        return AllItems.BELT_CONNECTOR.isIn(stack) || isReinforcedConnector(stack);
    }

    public static boolean isReinforcedRoute(Level level, BlockPos start, BlockPos end) {
        Route route = REINFORCED_ROUTE.get();
        return route != null && route.level() == level && route.start().equals(start) && route.end().equals(end);
    }

    // Enable the native connector's reinforced hooks only for the call that opted in.
    public static void withReinforcedRoute(Level level, BlockPos start, BlockPos end, Runnable action) {
        Route previous = REINFORCED_ROUTE.get();
        REINFORCED_ROUTE.set(new Route(level, start, end));
        try {
            action.run();
        } finally {
            if (previous == null) {
                REINFORCED_ROUTE.remove();
            } else {
                REINFORCED_ROUTE.set(previous);
            }
        }
    }

    public static int segmentCount(BlockPos start, BlockPos end) {
        return Math.max(Math.abs(end.getX() - start.getX()),
                Math.max(Math.abs(end.getY() - start.getY()), Math.abs(end.getZ() - start.getZ()))) + 1;
    }

    @Nullable
    public static String connectionIssue(Level level, BlockPos start, BlockPos end) {
        int length = segmentCount(start, end);
        if (length > ReinforcedBeltConfig.maxLength()) {
            return "too_long";
        }
        if (!routeLoaded(level, start, end)) {
            return "chunk_unloaded";
        }
        BlockState first = level.getBlockState(start);
        BlockState last = level.getBlockState(end);
        if (!ShaftBlock.isShaft(first) || !ShaftBlock.isShaft(last)) {
            return "invalid_shafts";
        }
        Direction.Axis axis = first.getValue(BlockStateProperties.AXIS);
        if (axis != last.getValue(BlockStateProperties.AXIS) || !alignedShafts(start, end, axis)) {
            return "invalid_shafts";
        }
        if (!(level.getBlockEntity(start) instanceof KineticBlockEntity firstShaft)
                || !(level.getBlockEntity(end) instanceof KineticBlockEntity lastShaft)) {
            return "invalid_shafts";
        }
        float firstSpeed = firstShaft.getTheoreticalSpeed();
        float lastSpeed = lastShaft.getTheoreticalSpeed();
        if (firstSpeed != 0 && lastSpeed != 0 && Math.signum(firstSpeed) != Math.signum(lastSpeed)) {
            return "opposing_shafts";
        }
        BlockPos step = stepBetween(start, end);
        for (int i = 0; i < length; i++) {
            BlockPos pos = offset(start, step, i);
            BlockState state = level.getBlockState(pos);
            boolean alignedPulley = ShaftBlock.isShaft(state) && state.getValue(BlockStateProperties.AXIS) == axis;
            if ((!alignedPulley && !state.canBeReplaced()) || state.getDestroySpeed(level, pos) == -1) {
                return "obstructed";
            }
        }
        return null;
    }

    static boolean alignedShafts(BlockPos start, BlockPos end, Direction.Axis axis) {
        BlockPos delta = end.subtract(start);
        if (axis.choose(delta.getX(), delta.getY(), delta.getZ()) != 0) {
            return false;
        }
        int x = Math.abs(delta.getX());
        int y = Math.abs(delta.getY());
        int z = Math.abs(delta.getZ());
        int span = Math.max(x, Math.max(y, z));
        return span > 0 && (x == 0 || x == span) && (y == 0 || y == span) && (z == 0 || z == span)
                && (axis != Direction.Axis.Y || x == 0 || z == 0);
    }

    public static double distanceToSpanSquared(BlockPos start, BlockPos end, Vec3 point) {
        Vec3 first = Vec3.atCenterOf(start);
        Vec3 span = Vec3.atCenterOf(end).subtract(first);
        double lengthSquared = span.lengthSqr();
        if (lengthSquared == 0) {
            return point.distanceToSqr(first);
        }
        double along = Mth.clamp(point.subtract(first).dot(span) / lengthSquared, 0, 1);
        return point.distanceToSqr(first.add(span.scale(along)));
    }

    public static BlockPos stepBetween(BlockPos start, BlockPos end) {
        return new BlockPos(Integer.compare(end.getX(), start.getX()),
                Integer.compare(end.getY(), start.getY()), Integer.compare(end.getZ(), start.getZ()));
    }

    public static BlockPos offset(BlockPos start, BlockPos step, int segments) {
        return start.offset(step.getX() * segments, step.getY() * segments, step.getZ() * segments);
    }

    public static boolean routeLoaded(Level level, BlockPos start, BlockPos end) {
        if (!level.isInWorldBounds(start) || !level.isInWorldBounds(end)) {
            return false;
        }
        int minX = SectionPos.blockToSectionCoord(Math.min(start.getX(), end.getX()));
        int maxX = SectionPos.blockToSectionCoord(Math.max(start.getX(), end.getX()));
        int minZ = SectionPos.blockToSectionCoord(Math.min(start.getZ(), end.getZ()));
        int maxZ = SectionPos.blockToSectionCoord(Math.max(start.getZ(), end.getZ()));
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if (!level.getChunkSource().hasChunk(x, z)) {
                    return false;
                }
            }
        }
        return true;
    }

    public static BlockPos endOf(BeltBlockEntity controller) {
        return offset(controller.getBlockPos(), BlockPos.containing(BeltHelper.getBeltVector(controller.getBlockState())),
                controller.beltLength - 1);
    }

    public static boolean routeAvailable(BeltBlockEntity controller) {
        return controller.isVirtual() || !isReinforced(controller.getBlockState())
                || (controller.beltLength >= 2 && routeLoaded(controller.getLevel(), controller.getBlockPos(), endOf(controller)));
    }

    public static BlockPos extensionTarget(BlockState endpoint, BlockPos pos) {
        BlockPos vector = BlockPos.containing(BeltHelper.getBeltVector(endpoint));
        return endpoint.getValue(BeltBlock.PART) == BeltPart.START ? pos.subtract(vector) : pos.offset(vector);
    }

    public static boolean isEndpoint(BlockState state) {
        BeltPart part = state.getValue(BeltBlock.PART);
        return part == BeltPart.START || part == BeltPart.END;
    }

    @Nullable
    public static String editIssue(Level level, BlockPos pos) {
        BeltBlockEntity belt = BeltHelper.getSegmentBE(level, pos);
        if (belt == null || belt.beltLength < 2 || belt.beltLength > ReinforcedBeltConfig.MAX_LENGTH) {
            return "incomplete";
        }
        if (!level.isLoaded(belt.getController())) {
            return "chunk_unloaded";
        }
        BeltBlockEntity controller = belt.getControllerBE();
        if (controller == null || !controller.isController() || controller.beltLength != belt.beltLength
                || !isReinforced(controller.getBlockState())
                || controller.getBlockState().getValue(BeltBlock.PART) != BeltPart.START) {
            return "incomplete";
        }
        BlockPos start = controller.getBlockPos();
        BlockPos end = endOf(controller);
        if (!routeLoaded(level, start, end)) {
            return "chunk_unloaded";
        }
        BlockPos current = start;
        for (int index = 0; index < controller.beltLength; index++) {
            if (current == null || !level.isLoaded(current)) {
                return "incomplete";
            }
            BlockState state = level.getBlockState(current);
            BeltBlockEntity segment = BeltHelper.getSegmentBE(level, current);
            if (!isReinforced(state) || segment == null || !segment.getController().equals(start)
                    || segment.index != index || segment.beltLength != belt.beltLength) {
                return "incomplete";
            }
            if (index == controller.beltLength - 1 && !current.equals(end)) {
                return "incomplete";
            }
            current = BeltBlock.nextSegmentPosition(state, current, true);
        }
        return current == null ? null : "incomplete";
    }

    public static void feedback(Player player, String key, Object... args) {
        if (!player.level().isClientSide) {
            player.displayClientMessage(Component.translatable("speleonautics.belt." + key, args), true);
        }
    }

    public static void dismantle(Level level, BlockPos origin, BlockState removed) {
        // Create's normal cleanup walks into neighboring chunks. Bound the same operation
        // to one reinforced span and avoid recursive neighbor removal for long belts.
        for (boolean forward : new boolean[] {true, false}) {
            BlockPos previous = origin;
            BlockPos pos = BeltBlock.nextSegmentPosition(removed, origin, forward);
            for (int i = 1; i < ReinforcedBeltConfig.MAX_LENGTH && pos != null && level.isInWorldBounds(pos); i++) {
                BlockState state = level.getBlockState(pos);
                if (!isReinforced(state) || !previous.equals(BeltBlock.nextSegmentPosition(state, pos, !forward))) {
                    break;
                }
                BlockPos next = BeltBlock.nextSegmentPosition(state, pos, forward);
                boolean pulley = state.getValue(BeltBlock.PART) != BeltPart.MIDDLE;
                Direction.Axis axis = ((BeltBlock) state.getBlock()).getRotationAxis(state);
                BlockState replacement = pulley
                        ? AllBlocks.SHAFT.getDefaultState().setValue(BlockStateProperties.AXIS, axis)
                        : Blocks.AIR.defaultBlockState();
                level.setBlock(pos, ProperWaterloggedBlock.withWater(level, replacement, pos),
                        Block.UPDATE_ALL | Block.UPDATE_MOVE_BY_PISTON);
                if (level.isLoaded(pos)) {
                    level.levelEvent(2001, pos, Block.getId(state));
                }
                previous = pos;
                pos = next;
            }
        }
    }

    private record Route(Level level, BlockPos start, BlockPos end) {}
}
