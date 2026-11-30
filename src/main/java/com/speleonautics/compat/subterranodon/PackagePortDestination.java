package com.speleonautics.compat.subterranodon;

import com.speleonautics.Speleonautics;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.JOMLConversion;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.HoldingSubLevel;
import dev.ryanhcode.sable.sublevel.tracking_points.SubLevelTrackingPointSavedData;
import dev.ryanhcode.sable.sublevel.tracking_points.TrackingPoint;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public final class PackagePortDestination {
    private static final String TRACKING_POINT = "port_tracking_point";
    private static final String ACCESS_FACE = "port_access_face";
    private final @Nullable UUID trackingId;
    private final Direction face;
    private @Nullable Location lastKnown;

    private PackagePortDestination(@Nullable UUID trackingId, Direction face, @Nullable Location lastKnown) {
        this.trackingId = trackingId;
        this.face = face;
        this.lastKnown = lastKnown;
    }

    public static void capture(ServerLevel level, BlockPos pos, Direction face, CompoundTag sample) {
        sample.putString(ACCESS_FACE, face.getName());
        if (Sable.HELPER.getContaining(level, pos) instanceof ServerSubLevel subLevel) {
            UUID point = track(level, pos, subLevel);
            sample.putUUID(TRACKING_POINT, point);
            Speleonautics.LOGGER.info("[Subterranodon] Sampled package port '{}' on sublevel {} with tracking point {}",
                    sample.getString("address"), subLevel.getUniqueId(), point);
        }
    }

    private static UUID track(ServerLevel level, BlockPos pos, ServerSubLevel subLevel) {
        // Filters sampling the same port share a saved Sable point.
        UUID id = UUID.nameUUIDFromBytes(("speleonautics:package_port/" + subLevel.getUniqueId() + "/" + pos.asLong())
                .getBytes(StandardCharsets.UTF_8));
        var points = SubLevelTrackingPointSavedData.getOrLoad(level);
        if (points.getTrackingPoint(id) == null) {
            Vec3 center = Vec3.atCenterOf(pos);
            points.setTrackingPoint(id, new TrackingPoint(true, subLevel.getUniqueId(),
                    subLevel.getLastSerializationPointer(), JOMLConversion.toJOML(center),
                    JOMLConversion.toJOML(subLevel.logicalPose().transformPosition(center))));
        }
        return id;
    }

    static @Nullable PackagePortDestination read(ServerLevel level, CompoundTag sample) {
        Direction face = Direction.byName(sample.getString(ACCESS_FACE));
        if (face == null) {
            face = Direction.UP;
        }
        if (sample.hasUUID(TRACKING_POINT)) {
            return readTracked(level, sample.getUUID(TRACKING_POINT), face);
        }
        BlockPos pos = BlockPos.of(sample.getLong("position"));
        if (Sable.HELPER.getContaining(level, pos) instanceof ServerSubLevel subLevel) {
            // Address filters sampled before tracking was added stored the backing block position.
            return readTracked(level, track(level, pos, subLevel), face);
        }
        var container = SubLevelContainer.getContainer(level);
        return container != null && container.inBounds(pos) ? null
                : new PackagePortDestination(null, face, worldLocation(pos, face));
    }

    private static @Nullable PackagePortDestination readTracked(ServerLevel level, UUID id, Direction face) {
        var destination = new PackagePortDestination(id, face, null);
        if (destination.locate(level) != null) {
            return destination;
        }
        var points = SubLevelTrackingPointSavedData.getOrLoad(level);
        TrackingPoint point = points.getTrackingPoint(id);
        if (point == null) {
            return null;
        }
        // Resolve an unloaded ship's saved pose once. Flight tickets load its world chunk.
        var saved = points.take(id, false);
        if (saved == null) {
            return null;
        }
        Vec3 mark = JOMLConversion.toMojang(saved.position());
        var pointer = point.lastSavedSubLevelPointer();
        destination.lastKnown = new Location(mark, mark.add(0, 3, 0), null,
                pointer == null ? new ChunkPos(BlockPos.containing(mark)) : pointer.chunkPos());
        return destination;
    }

    @Nullable Location locate(ServerLevel level) {
        if (this.trackingId == null) {
            return this.lastKnown;
        }
        TrackingPoint point = SubLevelTrackingPointSavedData.getOrLoad(level).getTrackingPoint(this.trackingId);
        if (point == null) {
            return null;
        }
        Vec3 center = JOMLConversion.toMojang(point.point());
        BlockPos pos = BlockPos.containing(center);
        if (!point.inSubLevel()) {
            return worldLocation(pos, Direction.UP);
        }
        var container = SubLevelContainer.getContainer(level);
        if (container == null) {
            return null;
        }
        if (container.getSubLevel(point.subLevelID()) instanceof ServerSubLevel subLevel && !subLevel.isRemoved()) {
            var pose = subLevel.logicalPose();
            ChunkPos anchor = new ChunkPos(BlockPos.containing(JOMLConversion.toMojang(pose.position())));
            this.lastKnown = new Location(pose.transformPosition(center),
                    pose.transformPosition(accessPoint(center, this.face)), pos, anchor);
            return this.lastKnown;
        }
        HoldingSubLevel held = container.getHoldingChunkMap().getHoldingSubLevel(point.subLevelID());
        if (held != null) {
            var pose = held.data().pose();
            this.lastKnown = new Location(pose.transformPosition(center),
                    pose.transformPosition(accessPoint(center, this.face)), null, held.pointer().chunkPos());
        }
        return this.lastKnown == null ? null
                : new Location(this.lastKnown.mark(), this.lastKnown.approach(), null, this.lastKnown.anchor());
    }

    private static Location worldLocation(BlockPos pos, Direction face) {
        Vec3 center = Vec3.atCenterOf(pos);
        return new Location(center, accessPoint(center, face), pos, null);
    }

    private static Vec3 accessPoint(Vec3 center, Direction face) {
        return center.add(face.getStepX() * 3.0, face.getStepY() * 3.0, face.getStepZ() * 3.0);
    }

    record Location(Vec3 mark, Vec3 approach, @Nullable BlockPos inventoryPos, @Nullable ChunkPos anchor) {
    }
}
