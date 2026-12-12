package com.speleonautics.compat.harness;

import com.speleonautics.Speleonautics;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.math.OrientedBoundingBox3d;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.EntityMovementExtension;
import dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.LevelExtension;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

public final class HarnessDismount {
    private static final double CONTACT_TOLERANCE = 1.0e-6;

    private HarnessDismount() {
    }

    public static @Nullable Vec3 findDeckLanding(Entity vehicle, LivingEntity passenger) {
        if (!(passenger instanceof ServerPlayer player) || !(vehicle instanceof LivingEntity dinosaur)
                || !dinosaur.isAlive() || !HarnessEquipHandler.isTremorsaurus(dinosaur)
                || !HarnessEquipHandler.isEquipped(dinosaur)
                || !(HarnessSubLevelManager.carriedSubLevel(dinosaur) instanceof ServerSubLevel deck)) {
            return null;
        }

        ServerLevel level = deck.getLevel();
        BlockPos center = deck.getPlot().getCenterBlock();
        AABB standingBounds = player.getLocalBoundsForPose(Pose.STANDING);
        var normal = deck.logicalPose().orientation().transform(0, 1, 0, new Vector3d());
        double rise = floorClearance(standingBounds, normal);
        Vec3 closest = null;
        double closestDistance = Double.POSITIVE_INFINITY;
        for (BlockPos panel : BlockPos.betweenClosed(center.offset(-1, 0, -1), center.offset(1, 0, 1))) {
            if (!HarnessSubLevelManager.isStarterPanel(deck, panel, level.getBlockState(panel))) {
                continue;
            }
            Vec3 feet = deck.logicalPose().transformPosition(Vec3.atBottomCenterOf(panel.above())).add(0, rise, 0);
            double distance = player.distanceToSqr(feet);
            if (distance < closestDistance && hasRoom(level, player, standingBounds.move(feet))) {
                closest = feet;
                closestDistance = distance;
            }
        }

        if (closest != null) {
            // Start following the deck immediately, including when the dinosaur is still moving.
            ((EntityMovementExtension) player).sable$setTrackingSubLevel(deck);
            Speleonautics.LOGGER.info("[Harness] Rider {} dismounted onto deck {} at {}",
                    player.getUUID(), deck.getUniqueId(), closest);
        } else {
            Speleonautics.LOGGER.info("[Harness] No clear panel on deck {} for rider {}; using ground dismount",
                    deck.getUniqueId(), player.getUUID());
        }
        return closest;
    }

    static double floorClearance(AABB passenger, Vector3d normal) {
        // A player remains upright on an angled floor. Its uphill corners need clearance too.
        return (Math.abs(normal.x) * passenger.getXsize() + Math.abs(normal.z) * passenger.getZsize())
                / (2 * Math.max(0.1, normal.y)) + CONTACT_TOLERANCE;
    }

    private static boolean hasRoom(ServerLevel level, ServerPlayer player, AABB bounds) {
        AABB interior = bounds.deflate(CONTACT_TOLERANCE);
        return level.getWorldBorder().isWithinBounds(bounds)
                && bounds.minY >= level.getMinBuildHeight() && bounds.maxY <= level.getMaxBuildHeight()
                && level.noCollision(player, interior)
                && level.getEntitiesOfClass(LivingEntity.class, interior,
                        entity -> entity != player && entity.isAlive() && !entity.isSpectator()).isEmpty()
                && !hitsSubLevel(level, player, interior);
    }

    private static boolean hitsSubLevel(ServerLevel level, ServerPlayer player, AABB bounds) {
        BoundingBox3d worldBounds = new BoundingBox3d(bounds);
        var vectors = ((LevelExtension) level).sable$getJOMLSink();
        var playerBox = new OrientedBoundingBox3d(vectors);
        var blockBox = new OrientedBoundingBox3d(vectors);
        var center = new Vector3d();
        var separation = new Vector3d();
        playerBox.getDimensions().set(bounds.getXsize(), bounds.getYsize(), bounds.getZsize());
        for (var subLevel : Sable.HELPER.getAllIntersecting(level, worldBounds)) {
            var pose = subLevel.logicalPose();
            // Transform the upright player box into plot coordinates to test rotated builds.
            pose.transformPositionInverse(worldBounds.center(center), playerBox.getPosition());
            pose.orientation().conjugate(playerBox.getOrientation());
            var localBounds = new BoundingBox3d(worldBounds).transformInverse(pose);
            AABB searchBounds = new AABB(localBounds.minX(), localBounds.minY(), localBounds.minZ(),
                    localBounds.maxX(), localBounds.maxY(), localBounds.maxZ());
            for (var shape : level.getBlockCollisions(player, searchBounds)) {
                for (AABB box : shape.toAabbs()) {
                    Vec3 blockCenter = box.getCenter();
                    blockBox.getPosition().set(blockCenter.x, blockCenter.y, blockCenter.z);
                    blockBox.getDimensions().set(box.getXsize(), box.getYsize(), box.getZsize());
                    if (OrientedBoundingBox3d.sat(playerBox, blockBox, separation).lengthSquared() > 0.0) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
