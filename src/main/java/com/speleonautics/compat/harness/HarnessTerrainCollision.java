package com.speleonautics.compat.harness;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.api.math.OrientedBoundingBox3d;
import dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.LevelExtension;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockCollisions;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3d;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

final class HarnessTerrainCollision {
    private static final double SAMPLE_DISTANCE = 0.03125;
    private static final double CONTACT_TOLERANCE = 1.0e-5;

    private HarnessTerrainCollision() {
    }

    static Deck deckShapes(SubLevel subLevel) {
        return deckShapes(subLevel, true);
    }

    static Deck deckShapes(SubLevel subLevel, boolean includePanels) {
        List<AABB> shapes = new ArrayList<>();
        BoundingBox3ic bounds = subLevel.getPlot().getBoundingBox();
        if (bounds.volume() <= 0) {
            return new Deck(shapes, null);
        }
        BlockPos center = subLevel.getPlot().getCenterBlock();
        Level level = subLevel.getLevel();
        for (BlockPos pos : BlockPos.betweenClosed(bounds.minX(), bounds.minY(), bounds.minZ(),
                bounds.maxX(), bounds.maxY(), bounds.maxZ())) {
            var state = level.getBlockState(pos);
            if (!state.isAir() && (includePanels || !HarnessSubLevelManager.isStarterPanel(subLevel, pos, state))) {
                double x = pos.getX() - center.getX() - 0.5;
                double y = pos.getY() - center.getY() - 1.0;
                double z = pos.getZ() - center.getZ() - 0.5;
                state.getCollisionShape(level, pos).forAllBoxes((minX, minY, minZ, maxX, maxY, maxZ) ->
                        shapes.add(new AABB(minX + x, minY + y, minZ + z, maxX + x, maxY + y, maxZ + z)));
            }
        }
        AABB combined = null;
        for (AABB shape : shapes) {
            combined = combined == null ? shape : combined.minmax(shape);
        }
        return new Deck(shapes, combined);
    }

    static double allowedFraction(CollisionGetter level, Deck deck, HarnessDeckPose from, HarnessDeckPose to) {
        return sweep(level, deck, from, to, null).fraction();
    }

    static Sweep sweep(CollisionGetter level, Deck deck, HarnessDeckPose from, HarnessDeckPose to,
            @Nullable SubLevel carried) {
        if (deck.bounds() == null) {
            return Sweep.CLEAR;
        }
        var start = new Transform(from);
        var end = new Transform(to);
        double angle = from.angleTo(to);
        double radius = radius(deck.bounds());
        // Each corner follows a circular arc plus linear translation between the two poses.
        double arcDeviation = radius * (1 - Math.cos(angle / 2));
        AABB swept = start.bounds(deck.bounds()).minmax(end.bounds(deck.bounds())).inflate(arcDeviation);
        List<Obstacle> terrain = terrainBoxes(level, swept);
        if (carried != null) {
            addSubLevelObstacles(carried, swept, terrain);
        }
        if (terrain.isEmpty() && insideWorld(level, swept)) {
            return Sweep.CLEAR;
        }

        var overlap = new Overlap(level);
        double distance = from.origin().distanceTo(to.origin()) + angle * radius;
        int samples = Math.max(1, Mth.ceil(distance / SAMPLE_DISTANCE));
        for (int step = 1; step <= samples; step++) {
            var transform = step == samples ? end : new Transform(from.interpolate(to, (double) step / samples));
            double safe = (double) (step - 1) / samples;
            if (!insideWorld(level, transform.bounds(deck.bounds()))) {
                return new Sweep(safe, null);
            }
            Obstacle hit = overlap.find(deck, transform, terrain);
            if (hit != null) {
                return new Sweep(safe, hit);
            }
        }
        return Sweep.CLEAR;
    }

    static boolean obstructed(CollisionGetter level, Deck deck, HarnessDeckPose pose) {
        if (deck.bounds() == null) {
            return false;
        }
        var transform = new Transform(pose);
        AABB bounds = transform.bounds(deck.bounds());
        return !insideWorld(level, bounds) || new Overlap(level).find(deck, transform, terrainBoxes(level, bounds)) != null;
    }

    static boolean touchesCargo(CollisionGetter level, Deck cargo, HarnessDeckPose pose, AABB space) {
        return cargo.bounds() != null && new Overlap(level).find(cargo, new Transform(pose),
                List.of(new Obstacle(space, space, null, null, null))) != null;
    }

    static AABB bounds(Deck deck, HarnessDeckPose pose) {
        return deck.bounds() == null ? new AABB(pose.origin(), pose.origin()) : new Transform(pose).bounds(deck.bounds());
    }

    private static double radius(AABB box) {
        return new Vec3(Math.max(Math.abs(box.minX), Math.abs(box.maxX)),
                Math.max(Math.abs(box.minY), Math.abs(box.maxY)),
                Math.max(Math.abs(box.minZ), Math.abs(box.maxZ))).length();
    }

    private static List<Obstacle> terrainBoxes(CollisionGetter level, AABB bounds) {
        List<Obstacle> boxes = new ArrayList<>();
        if (level instanceof Level) {
            addBlockObstacles(level, bounds, null, boxes);
        } else {
            for (VoxelShape terrain : level.getBlockCollisions(null, bounds)) {
                for (AABB box : terrain.toAabbs()) {
                    boxes.add(new Obstacle(box, box, null, null, null));
                }
            }
        }
        return boxes;
    }

    private static void addSubLevelObstacles(SubLevel carried, AABB bounds, List<Obstacle> boxes) {
        Level level = carried.getLevel();
        var worldBounds = new BoundingBox3d(bounds);
        for (SubLevel other : Sable.HELPER.getAllIntersecting(level, worldBounds)) {
            if (other == carried || other.isRemoved()) {
                continue;
            }
            AABB lookup = new BoundingBox3d(worldBounds).transformInverse(other.logicalPose()).toMojang();
            AABB plot = new BoundingBox3d(other.getPlot().getBoundingBox()).expand(1).toMojang();
            if (lookup.intersects(plot)) {
                addBlockObstacles(level, lookup.intersect(plot), other, boxes);
            }
        }
    }

    private static void addBlockObstacles(CollisionGetter level, AABB bounds, @Nullable SubLevel subLevel,
            List<Obstacle> boxes) {
        Pose3dc pose = subLevel == null ? null : subLevel.logicalPose();
        // Match the vanilla block collision query while retaining the source position for diagnostics.
        var collisions = new BlockCollisions<>(level, null, bounds, false, (position, shape) -> {
            BlockPos pos = position.immutable();
            if (subLevel != null && Sable.HELPER.getContaining(subLevel.getLevel(), pos) != subLevel) {
                return Boolean.TRUE;
            }
            for (AABB box : shape.toAabbs()) {
                AABB worldBox = pose == null ? box : new BoundingBox3d(box).transform(pose).toMojang();
                boxes.add(new Obstacle(box, worldBox, pose, pos, subLevel));
            }
            return Boolean.TRUE;
        });
        while (collisions.hasNext()) {
            collisions.next();
        }
    }

    private static boolean insideWorld(CollisionGetter level, AABB bounds) {
        return level.getWorldBorder().isWithinBounds(bounds) && bounds.minY >= level.getMinBuildHeight()
                && bounds.maxY <= level.getMaxBuildHeight();
    }

    private record Transform(HarnessDeckPose pose, Matrix3d axes) {
        Transform(HarnessDeckPose pose) {
            this(pose, new Matrix3d().rotation(pose.orientation()));
        }

        Vector3d center(AABB box) {
            Vec3 local = box.getCenter();
            return axes.transform(new Vector3d(local.x, local.y, local.z))
                    .add(pose.origin().x, pose.origin().y, pose.origin().z);
        }

        AABB bounds(AABB box) {
            Vector3d center = center(box);
            double x = box.getXsize() / 2, y = box.getYsize() / 2, z = box.getZsize() / 2;
            double extentX = Math.abs(axes.m00()) * x + Math.abs(axes.m10()) * y + Math.abs(axes.m20()) * z;
            double extentY = Math.abs(axes.m01()) * x + Math.abs(axes.m11()) * y + Math.abs(axes.m21()) * z;
            double extentZ = Math.abs(axes.m02()) * x + Math.abs(axes.m12()) * y + Math.abs(axes.m22()) * z;
            return new AABB(center.x - extentX, center.y - extentY, center.z - extentZ,
                    center.x + extentX, center.y + extentY, center.z + extentZ);
        }
    }

    private static final class Overlap {
        private static final Quaterniond IDENTITY = new Quaterniond();
        private final OrientedBoundingBox3d deckBox;
        private final OrientedBoundingBox3d worldBox;
        private final Vector3d separation = new Vector3d();

        Overlap(CollisionGetter level) {
            var vectors = ((LevelExtension) level).sable$getJOMLSink();
            this.deckBox = new OrientedBoundingBox3d(vectors);
            this.worldBox = new OrientedBoundingBox3d(vectors);
        }

        @Nullable Obstacle find(Deck deck, Transform transform, List<Obstacle> terrain) {
            AABB envelope = transform.bounds(deck.bounds());
            if (terrain.stream().noneMatch(obstacle -> envelope.intersects(obstacle.bounds()))) {
                return null;
            }
            deckBox.setOrientation(transform.pose().orientation());
            for (AABB shape : deck.shapes()) {
                AABB bounds = transform.bounds(shape).deflate(CONTACT_TOLERANCE);
                deckBox.setPosition(transform.center(shape));
                deckBox.getDimensions().set(Math.max(0, shape.getXsize() - 2 * CONTACT_TOLERANCE),
                        Math.max(0, shape.getYsize() - 2 * CONTACT_TOLERANCE),
                        Math.max(0, shape.getZsize() - 2 * CONTACT_TOLERANCE));
                for (Obstacle obstacle : terrain) {
                    if (!bounds.intersects(obstacle.bounds())) {
                        continue;
                    }
                    AABB box = obstacle.localBox();
                    Pose3dc pose = obstacle.pose();
                    Vec3 center = pose == null ? box.getCenter() : pose.transformPosition(box.getCenter());
                    worldBox.getPosition().set(center.x, center.y, center.z);
                    worldBox.getDimensions().set(box.getXsize(), box.getYsize(), box.getZsize());
                    worldBox.setOrientation(pose == null ? IDENTITY : pose.orientation());
                    if (pose != null) {
                        worldBox.getDimensions().mul(pose.scale());
                    }
                    if (OrientedBoundingBox3d.sat(deckBox, worldBox, separation).lengthSquared() > 0) {
                        return obstacle;
                    }
                }
            }
            return null;
        }
    }

    record Sweep(double fraction, @Nullable Obstacle obstacle) {
        static final Sweep CLEAR = new Sweep(1, null);

        boolean blocked() {
            return fraction < 1;
        }

        String describe(Level level) {
            if (obstacle == null || obstacle.position() == null) {
                return "world border or build height";
            }
            BlockPos pos = obstacle.position();
            String block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString();
            SubLevel other = obstacle.subLevel();
            return other == null ? block + " at " + pos.toShortString()
                    : block + " on sublevel " + other.getUniqueId() + " (plot " + pos.toShortString()
                            + ", world " + obstacle.bounds().getCenter() + ")";
        }
    }

    record Obstacle(AABB localBox, AABB bounds, @Nullable Pose3dc pose, @Nullable BlockPos position,
            @Nullable SubLevel subLevel) {}

    record Deck(List<AABB> shapes, @Nullable AABB bounds) {}
}
