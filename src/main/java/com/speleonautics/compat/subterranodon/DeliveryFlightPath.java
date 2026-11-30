package com.speleonautics.compat.subterranodon;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Plans ahead within the loaded area and repairs the local route as the bird moves. */
final class DeliveryFlightPath {
    private static final int CELL = 3;
    private static final double LOOK_AHEAD = 24.0;
    private static final double REACH = 1.65;
    private static final int SEARCH_BUDGET = 240;
    private static final int ROUTE_ATTEMPTS = 3;
    private final TamableAnimal bird;
    private final ServerLevel level;
    private final DeliveryChunkTickets tickets;
    private @Nullable Segment segment;
    private @Nullable Vec3 destination;
    private @Nullable Vec3 direct;
    private int directCheckTicks;
    private int attempts;
    private int retryDelay;

    DeliveryFlightPath(ServerLevel level, TamableAnimal bird) {
        this.bird = bird;
        this.level = level;
        this.tickets = new DeliveryChunkTickets(level, bird.getUUID());
    }

    void reset() {
        this.destination = null;
        this.direct = null;
        this.segment = null;
        this.attempts = 0;
        this.retryDelay = 0;
    }

    void close() {
        reset();
        this.tickets.close();
    }

    Step advance(Vec3 target, @Nullable ChunkPos destinationAnchor) {
        Vec3 from = this.bird.position();
        if (this.destination == null || this.destination.distanceToSqr(target) > 64.0) {
            reset();
            this.destination = target;
        }

        Vec3 offset = target.subtract(from);
        Vec3 ahead = offset.lengthSqr() <= LOOK_AHEAD * LOOK_AHEAD
                ? target : from.add(offset.normalize().scale(LOOK_AHEAD));
        this.tickets.follow(from, ahead, destinationAnchor);
        if (this.retryDelay > 0) {
            this.retryDelay--;
            return Step.WAIT;
        }
        if (this.direct != null && from.distanceToSqr(this.direct) <= REACH * REACH) {
            this.direct = null;
            this.attempts = 0;
        }

        if (this.segment == null) {
            if (this.direct != null && this.directCheckTicks-- > 0) {
                return Step.move(this.direct);
            }
            if (this.direct != null && clear(from, this.direct)) {
                this.directCheckTicks = 3;
                return Step.move(this.direct);
            }
            this.direct = null;
            if (!loaded(ahead)) {
                return Step.WAIT;
            }
            if (clear(from, ahead)) {
                this.direct = ahead;
                this.directCheckTicks = 3;
                return Step.move(ahead);
            }
            this.segment = new Segment(from, ahead, this.attempts);
            if (!this.segment.initialized()) {
                return retry();
            }
        }

        Step step = this.segment.advance(from);
        if (step.state == State.REACHED) {
            this.segment = null;
            this.attempts = 0;
            return Step.WAIT;
        }
        return step.state == State.BLOCKED ? retry() : step;
    }

    private Step retry() {
        this.segment = null;
        // The neighboring chunks in a wider detour can finish loading before the next search.
        this.retryDelay = 12;
        return ++this.attempts >= ROUTE_ATTEMPTS ? Step.BLOCKED : Step.WAIT;
    }

    boolean loaded(Vec3 pos) {
        return this.level.hasChunkAt(BlockPos.containing(pos));
    }

    private boolean clear(Vec3 from, Vec3 to) {
        Vec3 movement = to.subtract(from);
        int steps = Math.max(1, Mth.ceil(movement.length() / 0.9));
        AABB bounds = this.bird.getBoundingBox().move(from.subtract(this.bird.position())).deflate(1.0e-4);
        for (int i = 1; i <= steps; i++) {
            AABB sample = bounds.move(movement.scale((double) i / steps));
            if (!canOccupy(sample)) {
                return false;
            }
        }
        return true;
    }

    private boolean canOccupy(AABB box) {
        return box.minY >= this.level.getMinBuildHeight() && box.maxY < this.level.getMaxBuildHeight()
                && this.level.getWorldBorder().isWithinBounds(box)
                && this.level.hasChunkAt(BlockPos.containing(box.minX, box.minY, box.minZ))
                && this.level.hasChunkAt(BlockPos.containing(box.minX, box.minY, box.maxZ))
                && this.level.hasChunkAt(BlockPos.containing(box.maxX, box.minY, box.minZ))
                && this.level.hasChunkAt(BlockPos.containing(box.maxX, box.minY, box.maxZ))
                && this.level.noBlockCollision(this.bird, box);
    }

    private static BlockPos cell(Vec3 point) {
        return BlockPos.containing(point.x / CELL, point.y / CELL, point.z / CELL);
    }

    private static Vec3 center(BlockPos cell) {
        return new Vec3(cell.getX() * CELL + 1.5, cell.getY() * CELL, cell.getZ() * CELL + 1.5);
    }

    private final class Segment {
        private final BlockPos min;
        private final BlockPos max;
        private final Map<Edge, Boolean> edges = new HashMap<>();
        private final @Nullable DStarLite planner;
        private final @Nullable BlockPos goal;
        private @Nullable BlockPos current;
        private @Nullable BlockPos next;

        private Segment(Vec3 from, Vec3 ahead, int attempt) {
            BlockPos a = cell(from);
            BlockPos b = cell(ahead);
            int margin = 5 + 2 * attempt;
            this.min = new BlockPos(Math.min(a.getX(), b.getX()) - margin, Math.min(a.getY(), b.getY()) - 4,
                    Math.min(a.getZ(), b.getZ()) - margin);
            this.max = new BlockPos(Math.max(a.getX(), b.getX()) + margin, Math.max(a.getY(), b.getY()) + 6 + 3 * attempt,
                    Math.max(a.getZ(), b.getZ()) + margin);
            this.current = nearestCell(from, true, 2);
            // For a blocked first choice, search toward a higher point in the wider window.
            Vec3 detour = ahead.add(0, attempt * 6.0, 0);
            this.goal = nearestCell(detour, false, 2 + attempt);
            this.planner = this.current == null || this.goal == null ? null
                    : new DStarLite(this.current, this.goal, this::edgeClear);
        }

        private @Nullable BlockPos nearestCell(Vec3 point, boolean joining, int radius) {
            BlockPos nearest = null;
            double best = Double.POSITIVE_INFINITY;
            BlockPos at = cell(point);
            AABB birdBounds = bird.getBoundingBox().move(bird.position().scale(-1)).deflate(1.0e-4);
            for (BlockPos cursor : BlockPos.betweenClosed(at.offset(-radius, -radius, -radius),
                    at.offset(radius, radius, radius))) {
                Vec3 center = center(cursor);
                double score = center.distanceToSqr(point);
                if (score < best && contains(cursor) && canOccupy(birdBounds.move(center))
                        && (!joining || clear(point, center))) {
                    best = score;
                    nearest = cursor.immutable();
                }
            }
            return nearest;
        }

        private boolean contains(BlockPos pos) {
            return pos.getX() >= this.min.getX() && pos.getX() <= this.max.getX()
                    && pos.getY() >= this.min.getY() && pos.getY() <= this.max.getY()
                    && pos.getZ() >= this.min.getZ() && pos.getZ() <= this.max.getZ();
        }

        private boolean edgeClear(BlockPos a, BlockPos b) {
            return contains(a) && contains(b) && this.edges.computeIfAbsent(Edge.of(a, b),
                    edge -> clear(center(edge.a), center(edge.b)) && clear(center(edge.b), center(edge.a)));
        }

        boolean initialized() {
            return this.planner != null;
        }

        Step advance(Vec3 from) {
            if (this.next != null) {
                if (from.distanceToSqr(center(this.next)) <= REACH * REACH) {
                    this.current = this.next;
                    this.planner.moveStart(this.current);
                    this.next = null;
                } else if (clear(from, center(this.next))) {
                    return Step.move(center(this.next));
                } else {
                    this.edges.put(Edge.of(this.current, this.next), false);
                    this.planner.edgeChanged(this.current, this.next);
                    this.next = null;
                }
            }
            if (from.distanceToSqr(center(this.current)) > REACH * REACH && clear(from, center(this.current))) {
                return Step.move(center(this.current));
            }
            if (this.current.equals(this.goal)) {
                return Step.REACHED;
            }
            if (!this.planner.compute(SEARCH_BUDGET)) {
                return Step.WAIT;
            }
            if (!this.planner.hasRoute()) {
                return Step.BLOCKED;
            }
            this.next = this.planner.successor(this.current);
            return this.next == null ? Step.BLOCKED : Step.move(center(this.next));
        }
    }

    private record Edge(BlockPos a, BlockPos b) {
        static Edge of(BlockPos a, BlockPos b) {
            return a.compareTo(b) <= 0 ? new Edge(a, b) : new Edge(b, a);
        }
    }

    enum State { MOVING, WAITING, BLOCKED, REACHED }

    record Step(State state, @Nullable Vec3 waypoint) {
        private static final Step WAIT = new Step(State.WAITING, null);
        private static final Step BLOCKED = new Step(State.BLOCKED, null);
        private static final Step REACHED = new Step(State.REACHED, null);

        static Step move(Vec3 waypoint) {
            return new Step(State.MOVING, waypoint);
        }
    }
}
