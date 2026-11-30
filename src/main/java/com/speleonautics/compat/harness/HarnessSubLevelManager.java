package com.speleonautics.compat.harness;

import com.speleonautics.Speleonautics;
import com.speleonautics.blocks.ModBlocks;
import com.speleonautics.entities.HarnessEquipment;
import com.speleonautics.entities.HarnessEquipmentAccess;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.ticket.SubLevelLoadingTicketType;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

public final class HarnessSubLevelManager {
    static final int PLACEMENT_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private static final String CARRIER = "speleonautics:harness_carrier";
    private static final int MAX_X = 12;
    private static final int MAX_Z = 12;
    private static final int MAX_Y = 9;
    private static final SubLevelLoadingTicketType<UUID> TICKET = SubLevelLoadingTicketType.create(
            ResourceLocation.fromNamespaceAndPath(Speleonautics.MOD_ID, "harness"), UUIDUtil.CODEC);
    private static final Map<ServerSubLevel, Motion> MOTION = new WeakHashMap<>();
    private static final Map<LivingEntity, Long> RETRY_AT = new WeakHashMap<>();

    private HarnessSubLevelManager() {
    }

    static void registerTicketType() {
        // Class initialization registers the ticket before Sable reads saved worlds.
    }

    public static boolean create(ServerLevel level, LivingEntity dinosaur) {
        HarnessEquipment current = HarnessEquipmentAccess.getData(dinosaur);
        if (current.subLevelId() != null) {
            return carriedSubLevel(dinosaur) != null;
        }
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            Speleonautics.LOGGER.error("[Harness] No Sable container in {} for dinosaur {}",
                    level.dimension().location(), dinosaur.getUUID());
            return false;
        }

        Vec3 origin = deckOrigin(dinosaur, dinosaur.position());
        ServerSubLevel subLevel = null;
        try {
            subLevel = allocate(container, origin);
            var plot = subLevel.getPlot();
            plot.newEmptyChunk(plot.getCenterChunk());
            BlockState panel = ModBlocks.HARNESS_PANEL.get().defaultBlockState();
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    if (x == 0 && z == 1) {
                        continue;
                    }
                    BlockPos pos = plot.getCenterBlock().offset(x, 0, z);
                    if (!level.setBlock(pos, panel, PLACEMENT_FLAGS)) {
                        throw new IllegalStateException("Sable rejected a starter panel at " + pos);
                    }
                }
            }
            float yaw = heading(dinosaur);
            finishPlot(container, subLevel, origin, yaw);
            if (HarnessTerrainCollision.obstructed(level, HarnessTerrainCollision.deckShapes(subLevel),
                    origin, yaw)) {
                Speleonautics.LOGGER.info("[Harness] Deck creation blocked by terrain for dinosaur {} at {} in {}",
                        dinosaur.getUUID(), dinosaur.position(), level.dimension().location());
                discard(container, subLevel);
                return false;
            }
            bind(container, subLevel, dinosaur, origin);
            Speleonautics.LOGGER.info("[Harness] Created 3x3 deck with seat cutout {} for dinosaur {} in {} at {} (plot {}, mass {})",
                    subLevel.getUniqueId(), dinosaur.getUUID(), level.dimension().location(), origin,
                    plot.getCenterBlock(), subLevel.getMassTracker().getMass());
            return true;
        } catch (RuntimeException exception) {
            discard(container, subLevel);
            Speleonautics.LOGGER.error("[Harness] Deck creation failed for dinosaur {} in {} at {}",
                    dinosaur.getUUID(), level.dimension().location(), origin, exception);
            return false;
        }
    }

    static ServerSubLevel allocate(ServerSubLevelContainer container, Vec3 origin) {
        Pose3d initialPose = new Pose3d();
        initialPose.position().set(origin.x, origin.y, origin.z);
        return (ServerSubLevel) container.allocateNewSubLevel(initialPose);
    }

    static void finishPlot(ServerSubLevelContainer container, ServerSubLevel subLevel, Vec3 origin, float yaw) {
        subLevel.getPlot().updateBoundingBox();
        if (subLevel.isRemoved() || subLevel.getPlot().getBoundingBox().volume() <= 0) {
            throw new IllegalStateException("Sable removed the deck or recorded empty plot bounds");
        }
        // Refresh the center of mass after populating the empty plot.
        subLevel.buildMassTracker();
        subLevel.updateMergedMassData(1.0F);
        container.physicsSystem().getPipeline().onStatsChanged(subLevel);
        if (!applyPose(subLevel, origin, yaw)) {
            throw new IllegalStateException("Sable did not provide a valid deck rigid body");
        }
        subLevel.updateLastPose();
    }

    static void bind(ServerSubLevelContainer container, ServerSubLevel subLevel, LivingEntity dinosaur, Vec3 origin) {
        UUID carrier = dinosaur.getUUID();
        CompoundTag tag = subLevel.getUserDataTag();
        if (tag == null) {
            tag = new CompoundTag();
            subLevel.setUserDataTag(tag);
        }
        tag.putUUID(CARRIER, carrier);
        container.addForceLoadTicket(subLevel, TICKET, carrier);
        MOTION.put(subLevel, new Motion(origin, heading(dinosaur)));
        HarnessEquipment current = HarnessEquipmentAccess.getData(dinosaur);
        HarnessEquipmentAccess.setStackAndSubLevel(dinosaur, current.stack(), container.getLevel().dimension(),
                subLevel.getUniqueId());
        RETRY_AT.remove(dinosaur);
    }

    static void discard(ServerSubLevelContainer container, @Nullable ServerSubLevel subLevel) {
        if (subLevel != null && container.getSubLevel(subLevel.getUniqueId()) == subLevel) {
            container.removeSubLevel(subLevel, SubLevelRemovalReason.REMOVED);
        }
    }

    static void tick(ServerLevel level, LivingEntity dinosaur) {
        HarnessEquipment data = HarnessEquipmentAccess.getData(dinosaur);
        if (!dinosaur.isAlive()) {
            if (dinosaur.isDeadOrDying() && data.subLevelId() != null) {
                release(level, dinosaur, "carrier died");
            }
            return;
        }
        if (data.stack().isEmpty()) {
            if (data.subLevelId() != null) {
                release(level, dinosaur, "empty equipment");
            }
            return;
        }
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            return;
        }
        if (data.subLevelId() == null) {
            if (level.getGameTime() >= RETRY_AT.getOrDefault(dinosaur, 0L) && !create(level, dinosaur)) {
                RETRY_AT.put(dinosaur, level.getGameTime() + 100);
            }
            return;
        }
        if (!level.dimension().equals(data.dimension())) {
            return;
        }
        if (!(carriedSubLevel(dinosaur) instanceof ServerSubLevel subLevel)) {
            handleMissingDeck(container, dinosaur, data);
            return;
        }

        Vec3 origin = deckOrigin(dinosaur, dinosaur.position());
        Motion motion = MOTION.get(subLevel);
        if (motion == null || !dinosaur.getUUID().equals(owner(subLevel))) {
            if (owner(subLevel) == null) {
                removeLegacyCorners(level, subLevel);
                container.removeForceLoadTicket(subLevel, SubLevelLoadingTicketType.COMMAND_FORCED, Unit.INSTANCE);
            }
            bind(container, subLevel, dinosaur, origin);
            Speleonautics.LOGGER.info("[Harness] Restored deck {} for dinosaur {} in {} at {}",
                    subLevel.getUniqueId(), dinosaur.getUUID(), level.dimension().location(), origin);
            motion = MOTION.get(subLevel);
        }

        if (!motion.layoutChecked) {
            motion.layoutChecked = true;
            BlockPos seat = subLevel.getPlot().getCenterBlock().south();
            if (level.getBlockState(seat).is(ModBlocks.HARNESS_PANEL.get())
                    && level.setBlock(seat, Blocks.AIR.defaultBlockState(), PLACEMENT_FLAGS)) {
                Speleonautics.LOGGER.info("[Harness] Cleared rider seat on existing deck {}", subLevel.getUniqueId());
            }
        }

        float yaw = heading(dinosaur);
        float yawChange = Mth.wrapDegrees(yaw - motion.yaw);
        if (Math.abs(yawChange) > 0.001F) {
            double fraction = HarnessTerrainCollision.allowedFraction(level, HarnessTerrainCollision.deckShapes(subLevel),
                    origin, Vec3.ZERO, motion.yaw, yawChange);
            if (fraction < 1.0) {
                yaw = motion.yaw + yawChange * (float) fraction;
                if (dinosaur.getControllingPassenger() instanceof Player) {
                    dinosaur.setYRot(yaw);
                }
                motion.logObstruction(level, subLevel, "turning");
            }
        }
        dinosaur.setYBodyRot(yaw);
        motion.origin = origin;
        motion.yaw = yaw;
        updateMotion(level, subLevel, motion);
    }

    private static void handleMissingDeck(ServerSubLevelContainer container, LivingEntity dinosaur, HarnessEquipment data) {
        long now = container.getLevel().getGameTime();
        Long retry = RETRY_AT.get(dinosaur);
        if (retry == null) {
            RETRY_AT.put(dinosaur, now + 100);
            Speleonautics.LOGGER.warn("[Harness] Waiting for saved deck {} for dinosaur {} in {}",
                    data.subLevelId(), dinosaur.getUUID(), container.getLevel().dimension().location());
            return;
        }
        if (now < retry) {
            return;
        }

        UUID deckId = data.subLevelId();
        var holdingChunks = container.getHoldingChunkMap();
        var ticket = container.getAllTickets().get(deckId);
        var pointer = ticket == null ? null : ticket.getPointer();
        if (holdingChunks.getHoldingSubLevel(deckId) != null) {
            RETRY_AT.put(dinosaur, Long.MAX_VALUE);
            Speleonautics.LOGGER.warn("[Harness] Deck {} is in Sable storage and has not loaded", deckId);
            return;
        }
        if (pointer != null) {
            try {
                if (holdingChunks.getStorage().attemptLoadSubLevel(pointer.chunkPos(), pointer.local()) != null) {
                    RETRY_AT.put(dinosaur, Long.MAX_VALUE);
                    holdingChunks.snatchAndLoad(pointer, deckId);
                    return;
                }
            } catch (RuntimeException exception) {
                RETRY_AT.put(dinosaur, Long.MAX_VALUE);
                Speleonautics.LOGGER.error("[Harness] Could not read saved deck {} for dinosaur {}",
                        deckId, dinosaur.getUUID(), exception);
                return;
            }
        }
        Speleonautics.LOGGER.warn("[Harness] Saved deck {} is missing for dinosaur {}; recreating the starter deck",
                deckId, dinosaur.getUUID());
        HarnessEquipmentAccess.setData(dinosaur, data.withoutSubLevel());
        RETRY_AT.remove(dinosaur);
    }

    private static void removeLegacyCorners(ServerLevel level, ServerSubLevel subLevel) {
        BlockPos center = subLevel.getPlot().getCenterBlock();
        for (int x = -1; x <= 1; x += 2) {
            for (int z = -1; z <= 1; z += 2) {
                BlockPos corner = center.offset(x, 1, z);
                if (level.getBlockState(corner).is(ModBlocks.HARNESS_PANEL.get())) {
                    level.setBlock(corner, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }
    }

    static void physicsTick(SubLevelPhysicsSystem physics, double timeStep) {
        ServerLevel level = physics.getLevel();
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            return;
        }
        for (ServerSubLevel subLevel : container.getAllSubLevels()) {
            if (subLevel.isRemoved() || !isCarried(subLevel)) {
                continue;
            }
            Motion motion = MOTION.get(subLevel);
            if (motion == null) {
                // Sable can restore a force-loaded deck before its carrier's entity chunk.
                Pose3d previous = subLevel.logicalPose();
                BlockPos center = subLevel.getPlot().getCenterBlock();
                Vector3d top = previous.transformPosition(
                        new Vector3d(center.getX() + 0.5, center.getY() + 1.0, center.getZ() + 0.5));
                float yaw = (float) -Math.toDegrees(previous.orientation().getEulerAnglesYXZ(new Vector3d()).y);
                motion = new Motion(new Vec3(top.x, top.y, top.z), yaw);
                MOTION.put(subLevel, motion);
                Speleonautics.LOGGER.info("[Harness] Loaded saved deck {} in {}", subLevel.getUniqueId(),
                        level.dimension().location());
            }
            updateMotion(level, subLevel, motion);
        }
    }

    private static void updateMotion(ServerLevel level, ServerSubLevel subLevel, Motion motion) {
        if (!applyPose(subLevel, motion.origin, motion.yaw) && !motion.invalidBodyLogged) {
            motion.invalidBodyLogged = true;
            Speleonautics.LOGGER.error("[Harness] Rigid body unavailable for attached deck {} in {}",
                    subLevel.getUniqueId(), level.dimension().location());
        }
    }

    public static Vec3 limitMovement(Entity entity, Vec3 movement) {
        if (!(entity instanceof LivingEntity dinosaur) || movement.lengthSqr() < 1.0e-10
                || !HarnessEquipHandler.isTremorsaurus(entity)
                || (entity.level().isClientSide && !(entity.getControllingPassenger() instanceof Player rider
                        && rider.isLocalPlayer()))) {
            return movement;
        }
        SubLevel subLevel = carriedSubLevel(entity);
        if (subLevel == null) {
            return movement;
        }
        var level = dinosaur.level();
        Motion motion = subLevel instanceof ServerSubLevel server ? MOTION.get(server) : null;
        float yaw = motion == null ? heading(dinosaur) : motion.yaw;
        Vec3 origin = deckOrigin(dinosaur, dinosaur.position());
        var deck = HarnessTerrainCollision.deckShapes(subLevel);
        double fraction = HarnessTerrainCollision.allowedFraction(level, deck, origin, movement, yaw, 0);
        if (fraction == 1.0) {
            return movement;
        }
        if (motion != null && subLevel instanceof ServerSubLevel server) {
            motion.logObstruction(server.getLevel(), server, "moving");
        }
        return movement.scale(fraction);
    }

    public static void predictRiddenTurn(LivingEntity dinosaur, Player rider) {
        if (!dinosaur.level().isClientSide || !rider.isLocalPlayer() || !HarnessEquipHandler.isTremorsaurus(dinosaur)) {
            return;
        }
        SubLevel subLevel = carriedSubLevel(dinosaur);
        if (subLevel == null) {
            return;
        }
        float yaw = dinosaur.getYRot();
        float previousYaw = dinosaur.yRotO;
        float change = Mth.wrapDegrees(yaw - previousYaw);
        if (Math.abs(change) > 0.001F) {
            var deck = HarnessTerrainCollision.deckShapes(subLevel);
            double fraction = HarnessTerrainCollision.allowedFraction(dinosaur.level(), deck,
                    deckOrigin(dinosaur, dinosaur.position()), Vec3.ZERO, previousYaw, change);
            yaw = previousYaw + change * (float) fraction;
            dinosaur.setYRot(yaw);
        }
        dinosaur.setYBodyRot(yaw);
    }

    public static boolean blocksVehicleMove(Entity entity, Vec3 destination, float yaw) {
        if (!(entity instanceof LivingEntity dinosaur) || !HarnessEquipHandler.isTremorsaurus(entity)
                || !(carriedSubLevel(entity) instanceof ServerSubLevel subLevel)) {
            return false;
        }
        Motion motion = MOTION.get(subLevel);
        float fromYaw = motion == null ? heading(dinosaur) : motion.yaw;
        float turn = Mth.wrapDegrees(yaw - fromYaw);
        Vec3 movement = destination.subtract(entity.position());
        if (movement.equals(Vec3.ZERO) && turn == 0.0F) {
            return false;
        }
        ServerLevel level = subLevel.getLevel();
        var deck = HarnessTerrainCollision.deckShapes(subLevel);
        if (HarnessTerrainCollision.allowedFraction(level, deck, deckOrigin(dinosaur, entity.position()),
                movement, fromYaw, turn) == 1.0) {
            return false;
        }
        if (motion != null) {
            motion.logObstruction(level, subLevel, "riding");
        }
        return true;
    }

    public static void syncVehiclePose(Entity entity) {
        if (!(entity instanceof LivingEntity dinosaur) || !HarnessEquipHandler.isTremorsaurus(entity)
                || !(carriedSubLevel(entity) instanceof ServerSubLevel subLevel)) {
            return;
        }
        Motion motion = MOTION.get(subLevel);
        if (motion != null) {
            motion.origin = deckOrigin(dinosaur, dinosaur.position());
            motion.yaw = dinosaur.getYRot();
            dinosaur.setYBodyRot(motion.yaw);
            updateMotion(subLevel.getLevel(), subLevel, motion);
        }
    }

    public static void release(ServerLevel level, LivingEntity dinosaur, String reason) {
        HarnessEquipment data = HarnessEquipmentAccess.getData(dinosaur);
        if (data.subLevelId() == null) {
            return;
        }
        ServerLevel source = level.getServer().getLevel(data.dimension());
        ServerSubLevelContainer container = source == null ? null : SubLevelContainer.getContainer(source);
        if (container != null && container.getSubLevel(data.subLevelId()) instanceof ServerSubLevel subLevel
                && !subLevel.isRemoved()) {
            Motion attachedPose = MOTION.get(subLevel);
            unbind(container, subLevel, dinosaur.getUUID());
            int removedPanels = removeHarnessPanels(subLevel);
            if (!subLevel.isRemoved()) {
                var handle = RigidBodyHandle.of(subLevel);
                if (handle != null && handle.isValid()) {
                    if (attachedPose != null) {
                        // The remaining blocks must start falling from their carried position.
                        applyPose(subLevel, attachedPose.origin, attachedPose.yaw);
                    }
                    var pipeline = container.physicsSystem().getPipeline();
                    pipeline.resetVelocity(subLevel);
                    pipeline.wakeUp(subLevel);
                }
            }
            Speleonautics.LOGGER.info("[Harness] Released deck {} from dinosaur {} in {} ({}); removed {} panels",
                    data.subLevelId(), dinosaur.getUUID(), data.dimension().location(), reason, removedPanels);
        } else {
            Speleonautics.LOGGER.warn("[Harness] Could not release missing deck {} from dinosaur {} ({})",
                    data.subLevelId(), dinosaur.getUUID(), reason);
        }
        HarnessEquipmentAccess.setData(dinosaur, data.withoutSubLevel());
        RETRY_AT.remove(dinosaur);
    }

    private static int removeHarnessPanels(ServerSubLevel subLevel) {
        var bounds = subLevel.getPlot().getBoundingBox();
        ServerLevel level = subLevel.getLevel();
        int removed = 0;
        for (BlockPos pos : BlockPos.betweenClosed(bounds.minX(), bounds.minY(), bounds.minZ(),
                bounds.maxX(), bounds.maxY(), bounds.maxZ())) {
            if (level.getBlockState(pos).is(ModBlocks.HARNESS_PANEL.get())
                    && level.setBlock(pos, Blocks.AIR.defaultBlockState(), PLACEMENT_FLAGS)) {
                removed++;
            }
        }
        return removed;
    }

    static void unbind(ServerSubLevelContainer container, ServerSubLevel subLevel, UUID carrier) {
        CompoundTag tag = subLevel.getUserDataTag();
        if (tag != null) {
            tag.remove(CARRIER);
        }
        MOTION.remove(subLevel);
        boolean removedHarnessTicket = container.removeForceLoadTicket(subLevel, TICKET, carrier);
        if (!removedHarnessTicket) {
            container.removeForceLoadTicket(subLevel, SubLevelLoadingTicketType.COMMAND_FORCED, Unit.INSTANCE);
        }
    }

    private static @Nullable UUID owner(ServerSubLevel subLevel) {
        CompoundTag tag = subLevel.getUserDataTag();
        return tag != null && tag.hasUUID(CARRIER) ? tag.getUUID(CARRIER) : null;
    }

    public static @Nullable SubLevel carriedSubLevel(Entity entity) {
        HarnessEquipment data = HarnessEquipmentAccess.getData(entity);
        if (data.subLevelId() == null || !entity.level().dimension().equals(data.dimension())) {
            return null;
        }
        SubLevelContainer container = SubLevelContainer.getContainer(entity.level());
        SubLevel subLevel = container == null ? null : container.getSubLevel(data.subLevelId());
        return subLevel != null && !subLevel.isRemoved() ? subLevel : null;
    }

    public static boolean exceedsCap(ServerLevel level, BlockPos backingPos, BlockState state) {
        ServerSubLevel subLevel = carriedSubLevelAt(level, backingPos);
        return subLevel != null && !state.isAir() && !withinCap(subLevel, backingPos);
    }

    public static boolean allowBlockChange(ServerLevel level, BlockPos backingPos, BlockState oldState,
            BlockState newState) {
        ServerSubLevel subLevel = carriedSubLevelAt(level, backingPos);
        if (subLevel == null || oldState == newState) {
            return true;
        }
        if (isStarterPanel(subLevel, backingPos, oldState) && !newState.is(ModBlocks.HARNESS_PANEL.get())) {
            return false;
        }
        return newState.isAir() || withinCap(subLevel, backingPos);
    }

    public static boolean isPermanentPanel(ServerLevel level, BlockPos backingPos) {
        ServerSubLevel subLevel = carriedSubLevelAt(level, backingPos);
        return subLevel != null && isStarterPanel(subLevel, backingPos, level.getBlockState(backingPos));
    }

    static boolean isStarterPanel(ServerSubLevel subLevel, BlockPos backingPos, BlockState state) {
        BlockPos center = subLevel.getPlot().getCenterBlock();
        return state.is(ModBlocks.HARNESS_PANEL.get()) && backingPos.getY() == center.getY()
                && !backingPos.equals(center.south()) && Math.abs(backingPos.getX() - center.getX()) <= 1
                && Math.abs(backingPos.getZ() - center.getZ()) <= 1;
    }

    private static @Nullable ServerSubLevel carriedSubLevelAt(ServerLevel level, BlockPos backingPos) {
        SubLevel subLevel = Sable.HELPER.getContaining(level, backingPos);
        return subLevel instanceof ServerSubLevel server && !server.isRemoved() && isCarried(server) ? server : null;
    }

    public static boolean isCarried(ServerSubLevel subLevel) {
        return owner(subLevel) != null;
    }

    private static boolean withinCap(ServerSubLevel subLevel, BlockPos candidate) {
        var bounds = subLevel.getPlot().getBoundingBox();
        return Math.max(bounds.maxX(), candidate.getX()) - Math.min(bounds.minX(), candidate.getX()) + 1 <= MAX_X
                && Math.max(bounds.maxY(), candidate.getY()) - Math.min(bounds.minY(), candidate.getY()) + 1 <= MAX_Y
                && Math.max(bounds.maxZ(), candidate.getZ()) - Math.min(bounds.minZ(), candidate.getZ()) + 1 <= MAX_Z;
    }

    public static Vec3 deckOrigin(LivingEntity dinosaur, Vec3 feet) {
        return feet.add(0.0, dinosaur.getBbHeight() * 0.78 + 1.0, 0.0);
    }

    private static float heading(LivingEntity dinosaur) {
        return dinosaur.getControllingPassenger() instanceof Player ? dinosaur.getYRot() : dinosaur.yBodyRot;
    }

    public static void alignPose(Pose3d pose, SubLevel subLevel, Vec3 origin, float yaw) {
        BlockPos center = subLevel.getPlot().getCenterBlock();
        pose.orientation().rotationY(Math.toRadians(-yaw));
        Vector3d position = pose.position();
        pose.rotationPoint().sub(center.getX() + 0.5, center.getY() + 1.0, center.getZ() + 0.5, position);
        pose.orientation().transform(position).add(origin.x, origin.y, origin.z);
    }

    private static boolean applyPose(ServerSubLevel subLevel, Vec3 origin, float yaw) {
        RigidBodyHandle handle = RigidBodyHandle.of(subLevel);
        var centerOfMass = subLevel.getMassTracker().getCenterOfMass();
        if (handle == null || !handle.isValid() || centerOfMass == null || !centerOfMass.isFinite()) {
            return false;
        }
        Pose3d pose = subLevel.logicalPose();
        pose.rotationPoint().set(centerOfMass);
        alignPose(pose, subLevel, origin, yaw);
        handle.teleport(pose.position(), pose.orientation());
        SubLevelContainer.getContainer(subLevel.getLevel()).physicsSystem().getPipeline().resetVelocity(subLevel);
        subLevel.updateBoundingBox();
        return true;
    }

    private static final class Motion {
        private Vec3 origin;
        private float yaw;
        private long nextObstructionLog;
        private boolean invalidBodyLogged;
        private boolean layoutChecked;

        private Motion(Vec3 origin, float yaw) {
            this.origin = origin;
            this.yaw = yaw;
        }

        private void logObstruction(ServerLevel level, ServerSubLevel subLevel, String action) {
            long now = level.getGameTime();
            if (now >= this.nextObstructionLog) {
                this.nextObstructionLog = now + 100;
                Speleonautics.LOGGER.info("[Harness] Terrain blocked deck {} while {} in {} at {}",
                        subLevel.getUniqueId(), action, level.dimension().location(), this.origin);
            }
        }
    }
}
