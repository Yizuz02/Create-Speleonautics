package com.speleonautics.compat.harness;

import com.speleonautics.Speleonautics;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Checks the local part of Alex's Caves' owner-follow path on the server thread. */
public final class HarnessFollowNavigation {
    private static final int LOOKAHEAD_NODES = 3;
    private static final int RETRY_TICKS = 20;

    private List<BlockPos> waypoints = List.of();
    private int nextWaypoint;
    private @Nullable BlockPos detour;
    private @Nullable BlockPos ownerDestination;
    private @Nullable Path checkedPath;
    private long checkAt;
    private long requestAt;
    private long logAt;

    public static @Nullable ServerSubLevel deck(TamableAnimal animal) {
        if (HarnessEquipHandler.isTremorsaurus(animal)
                && HarnessSubLevelManager.carriedSubLevel(animal) instanceof ServerSubLevel deck) {
            return deck;
        }
        return null;
    }

    public static boolean ownerOnDeck(TamableAnimal animal, LivingEntity owner, SubLevel deck) {
        return owner.getVehicle() == animal || Sable.HELPER.getTrackingOrVehicleSubLevel(owner) == deck
                || Sable.HELPER.getContaining(owner) == deck;
    }

    public void tick(TamableAnimal animal, LivingEntity owner, ServerSubLevel deck, double speed) {
        ServerLevel level = deck.getLevel();
        var navigation = animal.getNavigation();
        long now = level.getGameTime();
        if (ownerOnDeck(animal, owner, deck) || HarnessSeatedCollision.sample(animal).current().sit() > 0) {
            if (!navigation.isDone()) {
                stop(animal);
            }
            clearDetours();
            ownerDestination = null;
            checkedPath = null;
            requestAt = now;
            return;
        }

        Path path = navigation.getPath();
        if (path != null && !path.isDone() && (path != checkedPath || now >= checkAt)) {
            checkedPath = path;
            checkAt = now + 4;
            var cargo = HarnessTerrainCollision.deckShapes(deck);
            var blocked = blockedSegment(animal, deck, cargo, path);
            if (blocked != null) {
                stop(animal);
                if (detour == null) {
                    waypoints = detourTargets(level, animal.position(), blocked, cargo.bounds());
                    nextWaypoint = 0;
                }
                detour = null;
                requestAt = now + (nextWaypoint < waypoints.size() ? 6 : RETRY_TICKS);
                if (now >= logAt) {
                    logAt = now + 100;
                    Speleonautics.LOGGER.info("[Harness] Deck {} follow {} blocked near {} by {}",
                            deck.getUniqueId(), blocked.turn() ? "turn" : "segment", blocked.to(),
                            blocked.sweep().describe(level));
                }
                return;
            }
        }

        if (now < requestAt) {
            return;
        }
        if (!navigation.isDone()) {
            if (detour == null && (ownerDestination == null || owner.blockPosition().distSqr(ownerDestination) >= 4)) {
                requestOwner(animal, owner, speed, now);
            }
            return;
        }
        if (detour != null && animal.distanceToSqr(Vec3.atBottomCenterOf(detour)) <= 2.25) {
            clearDetours();
        }
        detour = null;
        if (nextWaypoint < waypoints.size()) {
            detour = waypoints.get(nextWaypoint++);
            Vec3 target = Vec3.atBottomCenterOf(detour);
            navigation.moveTo(target.x, target.y, target.z, speed);
            requestAt = now + 6;
            Speleonautics.LOGGER.debug("[Harness] Deck {} trying follow detour at {}", deck.getUniqueId(), detour);
        } else {
            clearDetours();
            requestOwner(animal, owner, speed, now);
        }
    }

    private void requestOwner(TamableAnimal animal, LivingEntity owner, double speed, long now) {
        ownerDestination = owner.blockPosition();
        animal.getNavigation().moveTo(owner, speed);
        requestAt = now + RETRY_TICKS;
    }

    private void clearDetours() {
        detour = null;
        waypoints = List.of();
        nextWaypoint = 0;
    }

    private static void stop(TamableAnimal animal) {
        animal.getNavigation().stop();
        animal.getMoveControl().setWantedPosition(animal.getX(), animal.getY(), animal.getZ(), 0);
    }

    private static @Nullable BlockedSegment blockedSegment(TamableAnimal animal, ServerSubLevel deck,
            HarnessTerrainCollision.Deck cargo, Path path) {
        int next = path.getNextNodeIndex();
        var points = new ArrayList<Vec3>(LOOKAHEAD_NODES);
        // Citadel steers toward the bottom center of its nodes, including for wide mobs.
        for (int i = next; i < Math.min(next + LOOKAHEAD_NODES, path.getNodeCount()); i++) {
            points.add(Vec3.atBottomCenterOf(path.getNodePos(i)));
        }
        return checkSegments(deck.getLevel(), deck, cargo, HarnessSubLevelManager.navigationPose(animal, deck),
                animal.position(), HarnessSubLevelManager.navigationHeading(animal, deck), points);
    }

    static @Nullable BlockedSegment checkSegments(CollisionGetter level,
            @Nullable SubLevel deck, HarnessTerrainCollision.Deck cargo, HarnessDeckPose pose,
            Vec3 feet, float yaw, List<Vec3> points) {
        for (Vec3 to : points) {
            Vec3 travel = to.subtract(feet);
            // The first node can be the start of the path, already underneath the mob.
            if (travel.lengthSqr() < 0.36) {
                continue;
            }
            float heading = travel.horizontalDistanceSqr() < 1.0e-4 ? yaw : heading(travel);
            float change = Mth.wrapDegrees(heading - yaw);
            if (Math.abs(change) > 0.001f) {
                HarnessDeckPose turned = pose.turn(feet, change);
                var turn = HarnessTerrainCollision.sweep(level, cargo, pose, turned, deck);
                if (turn.blocked()) {
                    return new BlockedSegment(feet, to, true, turn);
                }
                pose = turned;
            }
            HarnessDeckPose next = pose.move(travel);
            var segment = HarnessTerrainCollision.sweep(level, cargo, pose, next, deck);
            if (segment.blocked()) {
                return new BlockedSegment(feet, to, false, segment);
            }
            pose = next;
            feet = to;
            yaw = heading;
        }
        return null;
    }

    private static float heading(Vec3 direction) {
        return (float) Math.toDegrees(Mth.atan2(-direction.x, direction.z));
    }

    private static List<BlockPos> detourTargets(ServerLevel level, Vec3 feet, BlockedSegment blockage,
            @Nullable AABB cargo) {
        var candidates = new ArrayList<BlockPos>(6);
        Vec3 forward = blockage.to().subtract(blockage.from()).multiply(1, 0, 1).normalize();
        Vec3 side = forward.horizontalDistanceSqr() < 1.0e-4 ? new Vec3(1, 0, 0)
                : new Vec3(-forward.z, 0, forward.x);
        double clearance = cargo == null ? 3 : Mth.clamp(Math.max(cargo.getXsize(), cargo.getZsize()) * 0.5 + 2, 3, 8);
        for (double offset : new double[] {clearance, clearance + 3, clearance + 5}) {
            // Try reaching each side of the blocked section through a separate Citadel route.
            for (int sign : new int[] {1, -1}) {
                BlockPos candidate = BlockPos.containing(blockage.from().add(side.scale(sign * offset)));
                if (level.hasChunkAt(candidate) && level.getWorldBorder().isWithinBounds(candidate)
                        && Vec3.atBottomCenterOf(candidate).distanceToSqr(feet) >= 4) {
                    candidates.add(candidate);
                }
            }
        }
        return candidates;
    }

    record BlockedSegment(Vec3 from, Vec3 to, boolean turn, HarnessTerrainCollision.Sweep sweep) {}
}
