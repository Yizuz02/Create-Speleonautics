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
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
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

        float yaw = heading(dinosaur);
        float sit = HarnessSeatedCollision.hasPose(dinosaur)
                ? HarnessSeatedCollision.sample(dinosaur).current().sit() : wantsToSit(dinosaur) ? 1 : 0;
        HarnessTorsoPose torso = HarnessTorsoPose.target(dinosaur, sit);
        HarnessDeckPose mount = torso.deck(dinosaur.position(), yaw, dinosaur.getScale());
        ServerSubLevel subLevel = null;
        try {
            subLevel = allocate(container, mount.origin());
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
            finishPlot(container, subLevel, mount);
            if (HarnessTerrainCollision.obstructed(level, HarnessTerrainCollision.deckShapes(subLevel), mount)) {
                Speleonautics.LOGGER.info("[Harness] Deck creation blocked by terrain for dinosaur {} at {} in {}",
                        dinosaur.getUUID(), dinosaur.position(), level.dimension().location());
                discard(container, subLevel);
                return false;
            }
            bind(container, subLevel, dinosaur, mount, yaw, sit);
            Speleonautics.LOGGER.info("[Harness] Created 3x3 deck with seat cutout {} for dinosaur {} in {} at {} (plot {}, mass {})",
                    subLevel.getUniqueId(), dinosaur.getUUID(), level.dimension().location(), mount.origin(),
                    plot.getCenterBlock(), subLevel.getMassTracker().getMass());
            return true;
        } catch (RuntimeException exception) {
            discard(container, subLevel);
            Speleonautics.LOGGER.error("[Harness] Deck creation failed for dinosaur {} in {} at {}",
                    dinosaur.getUUID(), level.dimension().location(), mount.origin(), exception);
            return false;
        }
    }

    static ServerSubLevel allocate(ServerSubLevelContainer container, Vec3 origin) {
        Pose3d initialPose = new Pose3d();
        initialPose.position().set(origin.x, origin.y, origin.z);
        return (ServerSubLevel) container.allocateNewSubLevel(initialPose);
    }

    static void finishPlot(ServerSubLevelContainer container, ServerSubLevel subLevel, HarnessDeckPose mount) {
        subLevel.getPlot().updateBoundingBox();
        if (subLevel.isRemoved() || subLevel.getPlot().getBoundingBox().volume() <= 0) {
            throw new IllegalStateException("Sable removed the deck or recorded empty plot bounds");
        }
        // Refresh the center of mass after populating the empty plot.
        subLevel.buildMassTracker();
        subLevel.updateMergedMassData(1.0F);
        container.physicsSystem().getPipeline().onStatsChanged(subLevel);
        if (!applyPose(subLevel, mount)) {
            throw new IllegalStateException("Sable did not provide a valid deck rigid body");
        }
        subLevel.updateLastPose();
    }

    static void bind(ServerSubLevelContainer container, ServerSubLevel subLevel, LivingEntity dinosaur,
            HarnessDeckPose mount, float yaw, float sit) {
        UUID carrier = dinosaur.getUUID();
        CompoundTag tag = subLevel.getUserDataTag();
        if (tag == null) {
            tag = new CompoundTag();
            subLevel.setUserDataTag(tag);
        }
        tag.putUUID(CARRIER, carrier);
        container.addForceLoadTicket(subLevel, TICKET, carrier);
        var motion = new Motion(mount);
        motion.feet = dinosaur.position();
        motion.yaw = yaw;
        motion.torso = HarnessTorsoPose.fromDeck(mount, motion.feet, yaw, dinosaur.getScale(), sit);
        MOTION.put(subLevel, motion);
        HarnessEquipment current = HarnessEquipmentAccess.getData(dinosaur);
        HarnessEquipmentAccess.setStackAndSubLevel(dinosaur, current.stack(), container.getLevel().dimension(),
                subLevel.getUniqueId());
        HarnessSeatedCollision.sync(dinosaur, motion.torso, motion.torso);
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
            HarnessSeatedCollision.finishUnequipping(dinosaur);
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

        Motion motion = MOTION.get(subLevel);
        if (motion == null || motion.feet == null || !dinosaur.getUUID().equals(owner(subLevel))) {
            if (owner(subLevel) == null) {
                removeLegacyCorners(level, subLevel);
                container.removeForceLoadTicket(subLevel, SubLevelLoadingTicketType.COMMAND_FORCED, Unit.INSTANCE);
            }
            HarnessDeckPose saved = HarnessDeckPose.from(subLevel, subLevel.logicalPose());
            bind(container, subLevel, dinosaur, saved, heading(dinosaur),
                    HarnessSeatedCollision.sample(dinosaur).current().sit());
            Speleonautics.LOGGER.info("[Harness] Restored deck {} for dinosaur {} in {} at {}",
                    subLevel.getUniqueId(), dinosaur.getUUID(), level.dimension().location(), saved.origin());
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

        var deck = HarnessTerrainCollision.deckShapes(subLevel);
        Vec3 feet = dinosaur.position();
        HarnessDeckPose translated = motion.mount.move(feet.subtract(motion.feet));
        float yaw = heading(dinosaur);
        float yawChange = Mth.wrapDegrees(yaw - motion.yaw);
        if (Math.abs(yawChange) > 0.001F) {
            HarnessDeckPose turned = translated.turn(feet, yawChange);
            var sweep = HarnessTerrainCollision.sweep(level, deck, translated, turned, null);
            double fraction = sweep.fraction();
            yaw = motion.yaw + yawChange * (float) fraction;
            translated = fraction == 1 ? turned : translated.interpolate(turned, fraction);
            if (fraction < 1) {
                if (dinosaur.getControllingPassenger() instanceof Player) {
                    dinosaur.setYRot(yaw);
                }
                motion.logObstruction(level, subLevel, "turning", sweep.describe(level));
            }
        }
        dinosaur.setYBodyRot(yaw);
        motion.feet = feet;
        motion.yaw = yaw;
        motion.mount = translated;
        updateTorso(level, dinosaur, subLevel, deck, motion);
        updateMotion(level, subLevel, motion);
    }

    private static boolean wantsToSit(LivingEntity dinosaur) {
        return dinosaur instanceof TamableAnimal animal && animal.isInSittingPose();
    }

    private static void updateTorso(ServerLevel level, LivingEntity dinosaur, ServerSubLevel subLevel,
            HarnessTerrainCollision.Deck deck, Motion motion) {
        float goal = wantsToSit(dinosaur) ? 1 : 0;
        HarnessTorsoPose previous = HarnessTorsoPose.fromDeck(motion.mount, motion.feet, motion.yaw,
                dinosaur.getScale(), motion.torso.sit());
        float sit = Mth.approach(previous.sit(), goal, 0.1f);
        if (Math.abs(goal - sit) < 1e-5f) {
            sit = goal;
        }
        boolean changingSeat = sit != previous.sit();
        if (changingSeat && motion.seatGoal != goal) {
            if (level.getGameTime() < motion.retrySeatAt) {
                return;
            }
            var seated = HarnessTorsoPose.target(dinosaur, goal);
            HarnessDeckPose end = seated.deck(motion.feet, motion.yaw, dinosaur.getScale());
            if (!canChangeSeat(level, dinosaur, subLevel, deck, motion, end, goal)) {
                motion.retrySeatAt = level.getGameTime() + 5;
                motion.alertSeatObstruction(level, dinosaur, subLevel, goal);
                HarnessSeatedCollision.sync(dinosaur, previous, previous);
                return;
            }
            motion.seatGoal = goal;
        }

        var target = HarnessTorsoPose.target(dinosaur, sit);
        HarnessDeckPose end = target.deck(motion.feet, motion.yaw, dinosaur.getScale());
        double fraction = HarnessTerrainCollision.allowedFraction(level, deck, motion.mount, end);
        if (changingSeat && (fraction < 1 || !canExpand(dinosaur, subLevel, end, sit))) {
            motion.alertSeatObstruction(level, dinosaur, subLevel, goal);
            HarnessSeatedCollision.sync(dinosaur, previous, previous);
            return;
        }
        motion.mount = fraction == 1 ? end : motion.mount.interpolate(end, fraction);
        motion.torso = fraction == 1 ? target
                : HarnessTorsoPose.fromDeck(motion.mount, motion.feet, motion.yaw, dinosaur.getScale(), sit);
        if (!changingSeat) {
            motion.seatGoal = -1;
            motion.retrySeatAt = 0;
        }
        HarnessSeatedCollision.sync(dinosaur, previous, motion.torso);
    }

    private static boolean canChangeSeat(ServerLevel level, LivingEntity dinosaur, ServerSubLevel subLevel,
            HarnessTerrainCollision.Deck deck, Motion motion, HarnessDeckPose end, float goal) {
        return canExpand(dinosaur, subLevel, end, goal)
                && HarnessTerrainCollision.allowedFraction(level, deck, motion.mount, end) == 1;
    }

    private static boolean canExpand(LivingEntity dinosaur, ServerSubLevel subLevel, HarnessDeckPose end, float sit) {
        return sit >= HarnessSeatedCollision.sample(dinosaur).current().sit()
                || HarnessSeatedCollision.hasExpansionRoom(dinosaur, sit,
                        HarnessTerrainCollision.deckShapes(subLevel, false), end);
    }

    static boolean canMount(LivingEntity dinosaur) {
        if (!(dinosaur.level() instanceof ServerLevel level)
                || !(carriedSubLevel(dinosaur) instanceof ServerSubLevel deck)) {
            return true;
        }
        Motion motion = MOTION.get(deck);
        if (motion == null || motion.torso == null || motion.torso.sit() == 0) {
            return true;
        }
        HarnessDeckPose end = HarnessTorsoPose.target(dinosaur, 0)
                .deck(dinosaur.position(), heading(dinosaur), dinosaur.getScale());
        if (canChangeSeat(level, dinosaur, deck, HarnessTerrainCollision.deckShapes(deck), motion, end, 0)) {
            return true;
        }
        motion.alertSeatObstruction(level, dinosaur, deck, 0);
        return false;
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
                motion = new Motion(HarnessDeckPose.from(subLevel, subLevel.logicalPose()));
                MOTION.put(subLevel, motion);
                Speleonautics.LOGGER.info("[Harness] Loaded saved deck {} in {}", subLevel.getUniqueId(),
                        level.dimension().location());
            }
            updateMotion(level, subLevel, motion);
        }
    }

    private static void updateMotion(ServerLevel level, ServerSubLevel subLevel, Motion motion) {
        if (!applyPose(subLevel, motion.mount) && !motion.invalidBodyLogged) {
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
        HarnessDeckPose from = activePose(dinosaur, subLevel, motion);
        var deck = HarnessTerrainCollision.deckShapes(subLevel);
        var sweep = HarnessTerrainCollision.sweep(level, deck, from, from.move(movement), null);
        double fraction = sweep.fraction();
        if (fraction == 1.0) {
            return movement;
        }
        if (motion != null && subLevel instanceof ServerSubLevel server) {
            motion.logObstruction(server.getLevel(), server, "moving", sweep.describe(level));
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
            var from = HarnessSeatedCollision.sample(dinosaur).current()
                    .deck(dinosaur.position(), previousYaw, dinosaur.getScale());
            double fraction = HarnessTerrainCollision.allowedFraction(dinosaur.level(), deck,
                    from, from.turn(dinosaur.position(), change));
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
        float fromYaw = motion == null || motion.feet == null ? heading(dinosaur) : motion.yaw;
        float turn = Mth.wrapDegrees(yaw - fromYaw);
        Vec3 movement = destination.subtract(entity.position());
        if (movement.equals(Vec3.ZERO) && turn == 0.0F) {
            return false;
        }
        ServerLevel level = subLevel.getLevel();
        var deck = HarnessTerrainCollision.deckShapes(subLevel);
        HarnessDeckPose from = activePose(dinosaur, subLevel, motion);
        HarnessDeckPose to = from.move(movement).turn(destination, turn);
        var sweep = HarnessTerrainCollision.sweep(level, deck, from, to, null);
        if (!sweep.blocked()) {
            return false;
        }
        if (motion != null) {
        motion.logObstruction(level, subLevel, "riding", sweep.describe(level));
        }
        return true;
    }

    public static void syncVehiclePose(Entity entity) {
        if (!(entity instanceof LivingEntity dinosaur) || !HarnessEquipHandler.isTremorsaurus(entity)
                || !(carriedSubLevel(entity) instanceof ServerSubLevel subLevel)) {
            return;
        }
        Motion motion = MOTION.get(subLevel);
        if (motion != null && motion.feet != null) {
            Vec3 feet = dinosaur.position();
            float yaw = dinosaur.getYRot();
            motion.mount = motion.mount.move(feet.subtract(motion.feet))
                    .turn(feet, Mth.wrapDegrees(yaw - motion.yaw));
            motion.feet = feet;
            motion.yaw = yaw;
            dinosaur.setYBodyRot(yaw);
            updateMotion(subLevel.getLevel(), subLevel, motion);
        }
    }

    private static HarnessDeckPose activePose(LivingEntity dinosaur, SubLevel deck, @Nullable Motion motion) {
        if (motion != null && motion.feet != null) {
            return motion.mount.move(dinosaur.position().subtract(motion.feet));
        }
        if (dinosaur.level().isClientSide && HarnessSeatedCollision.hasPose(dinosaur)) {
            return HarnessSeatedCollision.sample(dinosaur).current()
                    .deck(dinosaur.position(), heading(dinosaur), dinosaur.getScale());
        }
        return HarnessDeckPose.from(deck, deck.logicalPose());
    }

    static HarnessDeckPose navigationPose(LivingEntity dinosaur, ServerSubLevel deck) {
        return activePose(dinosaur, deck, MOTION.get(deck));
    }

    static float navigationHeading(LivingEntity dinosaur, ServerSubLevel deck) {
        Motion motion = MOTION.get(deck);
        return motion == null || motion.feet == null ? heading(dinosaur) : motion.yaw;
    }

    static HarnessDeckPose portalPose(LivingEntity dinosaur, ServerSubLevel deck, Vec3 feet, float yaw) {
        Motion motion = MOTION.get(deck);
        float oldYaw = motion == null || motion.feet == null ? heading(dinosaur) : motion.yaw;
        return activePose(dinosaur, deck, motion).move(feet.subtract(dinosaur.position()))
                .turn(feet, Mth.wrapDegrees(yaw - oldYaw));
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
                        applyPose(subLevel, attachedPose.mount);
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

    static boolean isStarterPanel(SubLevel subLevel, BlockPos backingPos, BlockState state) {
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

    private static float heading(LivingEntity dinosaur) {
        return dinosaur.getControllingPassenger() instanceof Player ? dinosaur.getYRot() : dinosaur.yBodyRot;
    }

    public static void alignPose(Pose3d pose, SubLevel subLevel, HarnessDeckPose mount) {
        BlockPos center = subLevel.getPlot().getCenterBlock();
        pose.orientation().set(mount.orientation());
        Vector3d position = pose.position();
        pose.rotationPoint().sub(center.getX() + 0.5, center.getY() + 1.0, center.getZ() + 0.5, position);
        pose.orientation().transform(position).add(mount.origin().x, mount.origin().y, mount.origin().z);
    }

    private static boolean applyPose(ServerSubLevel subLevel, HarnessDeckPose mount) {
        RigidBodyHandle handle = RigidBodyHandle.of(subLevel);
        var centerOfMass = subLevel.getMassTracker().getCenterOfMass();
        if (handle == null || !handle.isValid() || centerOfMass == null || !centerOfMass.isFinite()) {
            return false;
        }
        Pose3d pose = subLevel.logicalPose();
        pose.rotationPoint().set(centerOfMass);
        alignPose(pose, subLevel, mount);
        handle.teleport(pose.position(), pose.orientation());
        SubLevelContainer.getContainer(subLevel.getLevel()).physicsSystem().getPipeline().resetVelocity(subLevel);
        subLevel.updateBoundingBox();
        return true;
    }

    private static final class Motion {
        private HarnessDeckPose mount;
        private Vec3 feet;
        private float yaw;
        private HarnessTorsoPose torso;
        private float seatGoal = -1;
        private long retrySeatAt;
        private long nextSeatAlert;
        private long nextObstructionLog;
        private boolean invalidBodyLogged;
        private boolean layoutChecked;

        private Motion(HarnessDeckPose mount) {
            this.mount = mount;
        }

        private void alertSeatObstruction(ServerLevel level, LivingEntity dinosaur, ServerSubLevel subLevel, float goal) {
            long now = level.getGameTime();
            if (now < nextSeatAlert) {
                return;
            }
            nextSeatAlert = now + 60;
            if (dinosaur instanceof TamableAnimal animal && animal.getOwner() instanceof Player owner) {
                owner.displayClientMessage(Component.translatable(goal == 1
                        ? "message.speleonautics.harness.sit_blocked" : "message.speleonautics.harness.stand_blocked"), true);
            }
            logObstruction(level, subLevel, goal == 1 ? "sitting" : "standing", "insufficient transition clearance");
        }

        private void logObstruction(ServerLevel level, ServerSubLevel subLevel, String action, String obstacle) {
            long now = level.getGameTime();
            if (now >= this.nextObstructionLog) {
                this.nextObstructionLog = now + 100;
                Speleonautics.LOGGER.info("[Harness] Deck {} blocked while {} in {} at {} by {}",
                        subLevel.getUniqueId(), action, level.dimension().location(), this.mount.origin(), obstacle);
            }
        }
    }
}
