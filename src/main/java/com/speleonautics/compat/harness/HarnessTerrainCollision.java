package com.speleonautics.compat.harness;

import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

final class HarnessTerrainCollision {
    private static final double SAMPLE_DISTANCE = 0.0625;
    private static final double CONTACT_TOLERANCE = 1.0e-5;

    private HarnessTerrainCollision() {
    }

    static Deck deckShapes(SubLevel subLevel) {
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
            if (!state.isAir()) {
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

    static double allowedFraction(Level level, Deck deck, Vec3 from, Vec3 movement,
            float fromYaw, float yawChange) {
        AABB bounds = deck.bounds();
        if (bounds == null) {
            return 1.0;
        }
        var orientation = new Yaw(fromYaw);
        AABB sweptBounds;
        double radius = 0.0;
        if (yawChange == 0.0F) {
            sweptBounds = worldBounds(bounds, from, orientation).expandTowards(movement);
        } else {
            double x = Math.max(Math.abs(bounds.minX), Math.abs(bounds.maxX));
            double z = Math.max(Math.abs(bounds.minZ), Math.abs(bounds.maxZ));
            radius = Math.hypot(x, z);
            sweptBounds = new AABB(from.x - radius, from.y + bounds.minY, from.z - radius,
                    from.x + radius, from.y + bounds.maxY, from.z + radius).expandTowards(movement);
        }
        List<AABB> terrain = terrainBoxes(level, sweptBounds);
        if (terrain.isEmpty() && insideWorld(level, sweptBounds)) {
            return 1.0;
        }

        double distance = movement.length() + Math.abs(Math.toRadians(yawChange)) * radius;
        int samples = Math.max(1, Mth.ceil(distance / SAMPLE_DISTANCE));
        double accepted = 0.0;
        for (int sample = 1; sample <= samples; sample++) {
            double fraction = (double) sample / samples;
            Vec3 origin = from.add(movement.scale(fraction));
            Yaw sampleYaw = yawChange == 0.0F ? orientation : new Yaw(fromYaw + yawChange * (float) fraction);
            if (obstructed(level, deck, origin, sampleYaw, terrain)) {
                return accepted;
            }
            accepted = fraction;
        }
        return 1.0;
    }

    static boolean obstructed(Level level, Deck deck, Vec3 origin, float yaw) {
        if (deck.bounds() == null) {
            return false;
        }
        Yaw orientation = new Yaw(yaw);
        AABB envelope = worldBounds(deck.bounds(), origin, orientation);
        return obstructed(level, deck, origin, orientation, terrainBoxes(level, envelope));
    }

    private static List<AABB> terrainBoxes(Level level, AABB bounds) {
        List<AABB> boxes = new ArrayList<>();
        for (VoxelShape terrain : level.getBlockCollisions(null, bounds)) {
            boxes.addAll(terrain.toAabbs());
        }
        return boxes;
    }

    private static boolean insideWorld(Level level, AABB bounds) {
        return level.getWorldBorder().isWithinBounds(bounds) && bounds.minY >= level.getMinBuildHeight()
                && bounds.maxY <= level.getMaxBuildHeight();
    }

    private static boolean obstructed(Level level, Deck deck, Vec3 origin, Yaw yaw, List<AABB> terrainBoxes) {
        AABB envelope = worldBounds(deck.bounds(), origin, yaw);
        if (!insideWorld(level, envelope)) {
            return true;
        }
        if (terrainBoxes.stream().noneMatch(envelope::intersects)) {
            return false;
        }
        for (AABB shape : deck.shapes()) {
            AABB bounds = worldBounds(shape, origin, yaw);
            double centerX = (bounds.minX + bounds.maxX) * 0.5;
            double centerZ = (bounds.minZ + bounds.maxZ) * 0.5;
            double halfX = shape.getXsize() * 0.5;
            double halfZ = shape.getZsize() * 0.5;
            AABB interior = bounds.deflate(CONTACT_TOLERANCE);
            for (AABB terrain : terrainBoxes) {
                if (interior.intersects(terrain)
                        && overlaps(terrain, centerX, centerZ, halfX, halfZ, yaw)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static AABB worldBounds(AABB shape, Vec3 origin, Yaw yaw) {
        double x = (shape.minX + shape.maxX) * 0.5;
        double z = (shape.minZ + shape.maxZ) * 0.5;
        double centerX = origin.x + yaw.cos * x + yaw.sin * z;
        double centerZ = origin.z - yaw.sin * x + yaw.cos * z;
        double extentX = yaw.absCos * shape.getXsize() * 0.5 + yaw.absSin * shape.getZsize() * 0.5;
        double extentZ = yaw.absSin * shape.getXsize() * 0.5 + yaw.absCos * shape.getZsize() * 0.5;
        return new AABB(centerX - extentX, origin.y + shape.minY, centerZ - extentZ,
                centerX + extentX, origin.y + shape.maxY, centerZ + extentZ);
    }

    private static boolean overlaps(AABB box, double centerX, double centerZ, double halfX, double halfZ,
            Yaw yaw) {
        double x = (box.minX + box.maxX) * 0.5 - centerX;
        double z = (box.minZ + box.maxZ) * 0.5 - centerZ;
        double worldHalfX = box.getXsize() * 0.5;
        double worldHalfZ = box.getZsize() * 0.5;
        // The axis-aligned bounds check supplies the vertical and world-axis overlap.
        return Math.abs(yaw.cos * x - yaw.sin * z) < halfX + yaw.absCos * worldHalfX + yaw.absSin * worldHalfZ - CONTACT_TOLERANCE
                && Math.abs(yaw.sin * x + yaw.cos * z) < halfZ + yaw.absSin * worldHalfX + yaw.absCos * worldHalfZ - CONTACT_TOLERANCE;
    }

    private record Yaw(double cos, double sin, double absCos, double absSin) {
        private Yaw(float degrees) {
            this(Math.cos(Math.toRadians(-degrees)), Math.sin(Math.toRadians(-degrees)));
        }

        private Yaw(double cos, double sin) {
            this(cos, sin, Math.abs(cos), Math.abs(sin));
        }
    }

    record Deck(List<AABB> shapes, @Nullable AABB bounds) {
    }
}
