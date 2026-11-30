package com.speleonautics.compat.subterranodon;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;

/** Incremental shortest paths in a bounded, six-neighbor flight grid. */
final class DStarLite {
    private static final double INF = Double.POSITIVE_INFINITY;
    private final BiPredicate<BlockPos, BlockPos> traversable;
    private final Map<BlockPos, Double> g = new HashMap<>();
    private final Map<BlockPos, Double> rhs = new HashMap<>();
    private final Map<BlockPos, Entry> queued = new HashMap<>();
    private final PriorityQueue<Entry> open = new PriorityQueue<>(Comparator.comparing(Entry::key));
    private final BlockPos goal;
    private BlockPos start;
    private double moved;

    DStarLite(BlockPos start, BlockPos goal, BiPredicate<BlockPos, BlockPos> traversable) {
        this.start = start;
        this.goal = goal;
        this.traversable = traversable;
        this.rhs.put(goal, 0.0);
        enqueue(goal);
    }

    void moveStart(BlockPos next) {
        this.moved += this.start.distManhattan(next);
        this.start = next;
    }

    void edgeChanged(BlockPos first, BlockPos second) {
        update(first);
        update(second);
    }

    /** Returns true once the current start has a settled distance, including no path. */
    boolean compute(int budget) {
        for (int step = 0; step < budget; step++) {
            Entry top = peek();
            if (top == null || (top.key.compareTo(key(this.start)) >= 0 && distance(this.start) == estimate(this.start))) {
                return true;
            }
            this.open.remove();
            this.queued.remove(top.pos);
            BlockPos pos = top.pos;
            Key current = key(pos);
            if (top.key.compareTo(current) < 0) {
                enqueue(pos);
            } else if (distance(pos) > estimate(pos)) {
                this.g.put(pos, estimate(pos));
                updateNeighbors(pos);
            } else {
                this.g.remove(pos);
                update(pos);
                updateNeighbors(pos);
            }
        }
        return false;
    }

    @Nullable BlockPos successor(BlockPos pos) {
        BlockPos best = null;
        double cost = INF;
        for (Direction direction : Direction.values()) {
            BlockPos other = pos.relative(direction);
            double candidate = 1.0 + distance(other);
            if (candidate < cost && this.traversable.test(pos, other)) {
                cost = candidate;
                best = other;
            }
        }
        return best;
    }

    boolean hasRoute() {
        return Double.isFinite(distance(this.start));
    }

    private void updateNeighbors(BlockPos pos) {
        for (Direction direction : Direction.values()) {
            update(pos.relative(direction));
        }
    }

    private void update(BlockPos pos) {
        if (!pos.equals(this.goal)) {
            BlockPos best = successor(pos);
            if (best == null) {
                this.rhs.remove(pos);
            } else {
                this.rhs.put(pos, 1.0 + distance(best));
            }
        }
        this.queued.remove(pos);
        if (distance(pos) != estimate(pos)) {
            enqueue(pos);
        }
    }

    private void enqueue(BlockPos pos) {
        Entry entry = new Entry(pos, key(pos));
        this.queued.put(pos, entry);
        this.open.add(entry);
    }

    private @Nullable Entry peek() {
        while (!this.open.isEmpty() && this.queued.get(this.open.element().pos) != this.open.element()) {
            this.open.remove();
        }
        return this.open.peek();
    }

    private Key key(BlockPos pos) {
        double min = Math.min(distance(pos), estimate(pos));
        return new Key(min + this.start.distManhattan(pos) + this.moved, min);
    }

    private double distance(BlockPos pos) {
        return this.g.getOrDefault(pos, INF);
    }

    private double estimate(BlockPos pos) {
        return this.rhs.getOrDefault(pos, INF);
    }

    private record Entry(BlockPos pos, Key key) {
    }

    private record Key(double first, double second) implements Comparable<Key> {
        @Override
        public int compareTo(Key other) {
            int primary = Double.compare(this.first, other.first);
            return primary != 0 ? primary : Double.compare(this.second, other.second);
        }
    }
}
