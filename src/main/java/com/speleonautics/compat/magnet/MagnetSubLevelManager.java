package com.speleonautics.compat.magnet;

import com.speleonautics.Speleonautics;
import dev.ryanhcode.sable.api.physics.force.ForceGroups;
import dev.ryanhcode.sable.api.physics.force.QueuedForceGroup;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

public final class MagnetSubLevelManager {
    private static final ResourceLocation MOVING_METAL_BLOCK =
            ResourceLocation.fromNamespaceAndPath("alexscaves", "moving_metal_block");
    private static final ResourceLocation SCARLET_MAGNET =
            ResourceLocation.fromNamespaceAndPath("alexscaves", "scarlet_magnet");
    private static final ResourceLocation AZURE_MAGNET =
            ResourceLocation.fromNamespaceAndPath("alexscaves", "azure_magnet");
    private static final TagKey<Block> FERROMAGNETIC_BLOCKS = TagKey.create(
            Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("alexscaves", "ferromagnetic_blocks"));

    private static final double MAGNET_ACCELERATION = 180.0;
    private static final double LINEAR_ACCELERATION_LIMIT = 120.0;
    private static final double BRAKE_ACCELERATION = 200.0;
    private static final double DAMPING = 1.0;
    /** Half extent of the magnet block, used to measure the gap from its surface. */
    private static final double MAGNET_RADIUS = 0.5;
    private static final int MAGNET_SCAN_INTERVAL = 10;
    private static final int MAGNETIC_SCAN_INTERVAL = 40;
    private static final int MAX_RANGE = 64;
    private static final int MAX_SCANNED_CHUNKS = 1024;
    private static final int ASSEMBLY_COOLDOWN_TICKS = 100;

    private static final List<PendingGrab> PENDING = new ArrayList<>();
    private static final Map<ServerLevel, LevelState> LEVEL_STATES = new WeakHashMap<>();

    private MagnetSubLevelManager() {
    }

    public static boolean tryConvert(ServerLevel level, Entity entity) {
        if (!BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).equals(MOVING_METAL_BLOCK)) {
            return false;
        }

        final LevelState state = levelState(level);
        final long now = level.getGameTime();
        state.assemblyCooldowns.values().removeIf(expiry -> expiry <= now);

        final BlockPos anchor = BlockPos.containing(entity.position());
        if (state.assemblyCooldowns.containsKey(anchor)) {
            return false;
        }

        final PendingGrab grab = PendingGrab.parse(level, entity);
        if (grab == null) {
            return false;
        }

        PENDING.add(grab);
        return true;
    }

    public static void tick(ServerLevel level) {
        final LevelState state = levelState(level);
        processPending(level, state);

        final ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            return;
        }

        final long now = level.getGameTime();
        final Set<UUID> seen = new HashSet<>();
        final List<ServerSubLevel> subLevels = new ArrayList<>();

        for (SubLevel subLevel : new ArrayList<>(container.getAllSubLevels())) {
            if (!(subLevel instanceof ServerSubLevel serverSubLevel) || serverSubLevel.isRemoved()) {
                continue;
            }

            final UUID id = serverSubLevel.getUniqueId();
            seen.add(id);
            subLevels.add(serverSubLevel);
            state.caches.computeIfAbsent(id, ignored -> new BodyCache());
        }

        state.caches.keySet().retainAll(seen);

        if (now >= state.nextMagnetScan) {
            state.nextMagnetScan = now + MAGNET_SCAN_INTERVAL;

            // A magnet built on a sub-level lives in that sub-level's plot rather than in the world, so
            // the two sets are gathered separately and then matched against every body by range.
            final List<MagnetInfo> plotMagnets = new ArrayList<>();
            final List<MagnetInfo> worldMagnets = new ArrayList<>();
            final Set<BlockPos> worldSeen = new HashSet<>();

            for (ServerSubLevel subLevel : subLevels) {
                collectPlotMagnets(level, subLevel, plotMagnets);

                if (subLevel.boundingBox().volume() > 0.0) {
                    collectWorldMagnets(level, subLevel, worldSeen, worldMagnets);
                }
            }

            for (ServerSubLevel subLevel : subLevels) {
                if (subLevel.boundingBox().volume() <= 0.0) {
                    continue;
                }

                final List<MagnetInfo> found = new ArrayList<>();
                for (MagnetInfo magnet : worldMagnets) {
                    if (magnet.affects(subLevel)) {
                        found.add(magnet);
                    }
                }

                for (MagnetInfo magnet : plotMagnets) {
                    // A body cannot pull itself in with a magnet mounted to it.
                    if (!subLevel.getUniqueId().equals(magnet.owner()) && magnet.affects(subLevel)) {
                        found.add(magnet);
                    }
                }

                state.caches.get(subLevel.getUniqueId()).magnets = found;
            }
        }

        for (ServerSubLevel subLevel : subLevels) {
            final BodyCache cache = state.caches.get(subLevel.getUniqueId());
            if (now >= cache.nextMagneticScan) {
                cache.magnetic = containsFerromagneticBlock(subLevel);
                cache.nextMagneticScan = now + (cache.magnetic ? MAGNETIC_SCAN_INTERVAL : 5);
            }
        }
    }

    public static void physicsTick(SubLevelPhysicsSystem physicsSystem, double timeStep) {
        final ServerLevel level = physicsSystem.getLevel();
        final ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            return;
        }

        final LevelState state = LEVEL_STATES.get(level);
        if (state == null || state.caches.isEmpty()) {
            return;
        }

        for (ServerSubLevel subLevel : container.getAllSubLevels()) {
            if (subLevel.isRemoved()) {
                continue;
            }

            final BodyCache cache = state.caches.get(subLevel.getUniqueId());
            if (cache == null || !cache.magnetic || cache.magnets.isEmpty()) {
                continue;
            }

            applyMagnets(level, subLevel, cache.magnets, timeStep);
        }
    }

    private static void applyMagnets(
            ServerLevel level,
            ServerSubLevel subLevel,
            List<MagnetInfo> magnets,
            double timeStep) {
        final RigidBodyHandle handle = RigidBodyHandle.of(subLevel);
        if (handle == null || subLevel.getMassTracker() == null) {
            return;
        }

        final double mass = subLevel.getMassTracker().getMass();
        if (!(mass > 0.0) || !Double.isFinite(mass)) {
            return;
        }

        // Sable's bounding box is already in world space.
        final BoundingBox3dc bounds = subLevel.boundingBox();
        final Vector3d bodyCenter = bounds.center(new Vector3d());
        final double halfX = (bounds.maxX() - bounds.minX()) / 2.0;
        final double halfY = (bounds.maxY() - bounds.minY()) / 2.0;
        final double halfZ = (bounds.maxZ() - bounds.minZ()) / 2.0;

        final Vector3d linearVelocity = handle.getLinearVelocity(new Vector3d());
        final Vector3d pull = new Vector3d();
        final Vector3d brake = new Vector3d();
        final Vector3d toMagnet = new Vector3d();
        boolean any = false;

        for (MagnetInfo magnet : magnets) {
            if (!magnet.isActive(level)) {
                continue;
            }

            toMagnet.set(magnet.center().x(), magnet.center().y(), magnet.center().z()).sub(bodyCenter);
            final double distance = toMagnet.length();
            if (distance < 1.0e-3) {
                continue;
            }

            toMagnet.div(distance);

            // How far the body's own volume reaches along the magnet direction.
            final double bodyRadius = Math.abs(toMagnet.x) * halfX
                    + Math.abs(toMagnet.y) * halfY
                    + Math.abs(toMagnet.z) * halfZ;
            final double gap = distance - bodyRadius - MAGNET_RADIUS;
            final double approachSpeed = linearVelocity.dot(toMagnet);
            final double strength = Math.min(
                    MAGNET_ACCELERATION / Math.max(1.0, distance),
                    LINEAR_ACCELERATION_LIMIT);

            if (magnet.azure()) {
                // Pushing away always increases the gap, so it can never collide.
                pull.fma(-strength, toMagnet);
                any = true;
                continue;
            }

            // Scarlet pulls the body in, so it must be stopped before it reaches the magnet.
            final double stoppingDistance = approachSpeed > 0.0
                    ? (approachSpeed * approachSpeed) / (2.0 * BRAKE_ACCELERATION)
                    : 0.0;

            if (stoppingDistance >= gap) {
                if (approachSpeed > 1.0e-4) {
                    // Kill only the approaching component, never reverse it.
                    final double braking = Math.min(approachSpeed / timeStep, BRAKE_ACCELERATION);
                    brake.fma(braking, toMagnet);
                    any = true;
                }
                continue;
            }

            pull.fma(strength, toMagnet);
            any = true;
        }

        if (!any) {
            return;
        }

        pull.fma(-DAMPING, linearVelocity);

        final double pullMagnitude = pull.length();
        if (pullMagnitude > LINEAR_ACCELERATION_LIMIT) {
            pull.mul(LINEAR_ACCELERATION_LIMIT / pullMagnitude);
        }

        final Vector3d acceleration = pull.sub(brake);
        if (acceleration.lengthSquared() < 1.0e-8) {
            return;
        }

        // Sable expects impulses in body-local space.
        subLevel.logicalPose().orientation().transformInverse(acceleration);
        acceleration.mul(mass * timeStep);

        final QueuedForceGroup group = subLevel.getOrCreateQueuedForceGroup(ForceGroups.MAGNETIC_FORCE.get());
        group.getForceTotal().applyLinearImpulse(acceleration);
    }

    private static void processPending(ServerLevel level, LevelState state) {
        final Iterator<PendingGrab> iterator = PENDING.iterator();

        while (iterator.hasNext()) {
            final PendingGrab grab = iterator.next();
            if (!grab.matches(level) || !grab.isReady(level)) {
                continue;
            }

            iterator.remove();
            try {
                grab.restoreAndAssemble(level);
            } catch (Exception exception) {
                Speleonautics.LOGGER.error(
                        "Failed to assemble a magnet grab at {}; Alex's Caves will handle the next grab normally",
                        grab.anchor(),
                        exception);
                state.assemblyCooldowns.put(grab.anchor(), level.getGameTime() + ASSEMBLY_COOLDOWN_TICKS);
            }
        }
    }

    /** Magnets that sit in the world, sharing one pass over the chunks between all bodies. */
    private static void collectWorldMagnets(
            ServerLevel level,
            ServerSubLevel subLevel,
            Set<BlockPos> seen,
            List<MagnetInfo> out) {
        final AABB area = subLevel.boundingBox().toMojang().inflate(MAX_RANGE + 2.0);
        final int minChunkX = net.minecraft.util.Mth.floor(area.minX) >> 4;
        final int maxChunkX = net.minecraft.util.Mth.floor(area.maxX) >> 4;
        final int minChunkZ = net.minecraft.util.Mth.floor(area.minZ) >> 4;
        final int maxChunkZ = net.minecraft.util.Mth.floor(area.maxZ) >> 4;
        int scannedChunks = 0;

        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                if (++scannedChunks > MAX_SCANNED_CHUNKS) {
                    return;
                }

                final LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (chunk == null) {
                    continue;
                }

                for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
                    final BlockPos pos = blockEntity.getBlockPos();
                    if (!seen.add(pos)) {
                        continue;
                    }

                    final MagnetInfo magnet = MagnetInfo.readWorld(level, pos);
                    if (magnet != null) {
                        out.add(magnet);
                    }
                }
            }
        }
    }

    /**
     * Magnets built on the given sub-level. They live in its plot, so they are read straight from the
     * plot's chunks and their positions are converted to world space through the sub-level pose.
     */
    private static void collectPlotMagnets(ServerLevel level, ServerSubLevel subLevel, List<MagnetInfo> out) {
        final UUID owner = subLevel.getUniqueId();

        for (PlotChunkHolder holder : subLevel.getPlot().getLoadedChunks()) {
            final LevelChunk chunk = holder.getChunk();
            if (chunk == null) {
                continue;
            }

            for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
                final BlockPos localPos = blockEntity.getBlockPos();
                final Vec3 worldCenter = subLevel.logicalPose()
                        .transformPosition(Vec3.atCenterOf(localPos));

                final MagnetInfo magnet = MagnetInfo.readPlot(level, chunk, owner, localPos, worldCenter);
                if (magnet != null) {
                    out.add(magnet);
                }
            }
        }
    }

    private static boolean containsFerromagneticBlock(ServerSubLevel subLevel) {
        for (PlotChunkHolder holder : subLevel.getPlot().getLoadedChunks()) {
            final LevelChunk chunk = holder.getChunk();
            if (chunk == null) {
                continue;
            }

            for (LevelChunkSection section : chunk.getSections()) {
                if (section != null
                        && !section.hasOnlyAir()
                        && section.maybeHas(state -> state.is(FERROMAGNETIC_BLOCKS))) {
                    return true;
                }
            }
        }

        return false;
    }

    private static LevelState levelState(ServerLevel level) {
        return LEVEL_STATES.computeIfAbsent(level, ignored -> new LevelState());
    }

    private static final class LevelState {
        private final Map<UUID, BodyCache> caches = new HashMap<>();
        private final Map<BlockPos, Long> assemblyCooldowns = new HashMap<>();
        private long nextMagnetScan;
    }

    private static final class BodyCache {
        private List<MagnetInfo> magnets = List.of();
        private boolean magnetic;
        private long nextMagneticScan;
    }

    /**
     * A magnet block. {@link #pos} and {@link #chunk} are plot-local for a magnet built on a sub-level,
     * and world-space with a null chunk otherwise. {@link #center} is always world space, which is what
     * the force model needs.
     *
     * @param owner the sub-level the magnet is built on, or null when it sits in the world
     */
    private record MagnetInfo(
            BlockPos pos,
            boolean azure,
            Direction facing,
            int range,
            Vec3 center,
            @Nullable UUID owner,
            @Nullable LevelChunk chunk) {

        static @Nullable MagnetInfo readWorld(ServerLevel level, BlockPos pos) {
            final BlockState state = level.getBlockState(pos);
            if (!isMagnet(state) || !isPowered(state)) {
                return null;
            }

            final boolean azure = isAzure(state);
            final Direction facing = state.hasProperty(BlockStateProperties.FACING)
                    ? state.getValue(BlockStateProperties.FACING)
                    : Direction.UP;

            return new MagnetInfo(
                    pos.immutable(),
                    azure,
                    facing,
                    rangeOf(level.getBlockEntity(pos), level) + (azure ? 0 : 1),
                    Vec3.atCenterOf(pos),
                    null,
                    null);
        }

        static @Nullable MagnetInfo readPlot(
                ServerLevel level,
                LevelChunk chunk,
                UUID owner,
                BlockPos localPos,
                Vec3 worldCenter) {
            final BlockState state = chunk.getBlockState(localPos);
            if (!isMagnet(state) || !isPowered(state)) {
                return null;
            }

            final boolean azure = isAzure(state);
            final Direction facing = state.hasProperty(BlockStateProperties.FACING)
                    ? state.getValue(BlockStateProperties.FACING)
                    : Direction.UP;

            return new MagnetInfo(
                    localPos.immutable(),
                    azure,
                    facing,
                    rangeOf(chunk.getBlockEntity(localPos), level) + (azure ? 0 : 1),
                    worldCenter,
                    owner,
                    chunk);
        }

        private static boolean isMagnet(BlockState state) {
            final ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
            return id.equals(AZURE_MAGNET) || id.equals(SCARLET_MAGNET);
        }

        private static boolean isAzure(BlockState state) {
            return BuiltInRegistries.BLOCK.getKey(state.getBlock()).equals(AZURE_MAGNET);
        }

        private static boolean isPowered(BlockState state) {
            return state.hasProperty(BlockStateProperties.POWERED)
                    && state.getValue(BlockStateProperties.POWERED);
        }

        private static int rangeOf(@Nullable BlockEntity blockEntity, ServerLevel level) {
            int extenderIngots = 0;
            int retracterIngots = 0;
            if (blockEntity != null) {
                final CompoundTag tag = blockEntity.saveWithoutMetadata(level.registryAccess());
                extenderIngots = tag.getInt("ExtenderIngots");
                retracterIngots = tag.getInt("RetractorIngots");
            }

            return net.minecraft.util.Mth.clamp(
                    5 + extenderIngots - retracterIngots, 1, 64);
        }

        boolean isActive(ServerLevel level) {
            // A world magnet can be unloaded; a plot magnet lives as long as its plot chunk does.
            if (this.chunk == null && !level.isLoaded(this.pos)) {
                return false;
            }

            final BlockState state = this.chunk != null
                    ? this.chunk.getBlockState(this.pos)
                    : level.getBlockState(this.pos);

            return isMagnet(state)
                    && isAzure(state) == this.azure
                    && isPowered(state);
        }

        /** Range test against the sub-level's world bounds, using the magnet's world-space centre. */
        boolean affects(ServerSubLevel subLevel) {
            final double half = MAGNET_RADIUS;
            double minX = this.center.x - half;
            double minY = this.center.y - half;
            double minZ = this.center.z - half;
            double maxX = this.center.x + half;
            double maxY = this.center.y + half;
            double maxZ = this.center.z + half;

            final double extension = this.range - 1.0;
            switch (this.facing) {
                case UP -> maxY += extension;
                case DOWN -> minY -= extension;
                case EAST -> maxX += extension;
                case WEST -> minX -= extension;
                case SOUTH -> maxZ += extension;
                case NORTH -> minZ -= extension;
                default -> {
                }
            }

            return new AABB(minX, minY, minZ, maxX, maxY, maxZ)
                    .intersects(subLevel.boundingBox().toMojang());
        }
    }
}
