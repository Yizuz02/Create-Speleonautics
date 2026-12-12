package com.speleonautics.compat.harness;

import com.speleonautics.Speleonautics;
import com.speleonautics.entities.HarnessEquipmentAccess;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.index.SableTags;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.ticks.LevelChunkTicks;
import net.minecraft.world.ticks.LevelTicks;
import net.minecraft.world.ticks.ScheduledTick;
import net.minecraft.world.ticks.TickContainerAccess;
import org.jetbrains.annotations.Nullable;

public final class HarnessPortalTransfer {
    private final ServerSubLevelContainer sourceContainer;
    private final ServerSubLevel source;
    private final ServerSubLevelContainer targetContainer;
    private final ServerSubLevel target;
    private final HarnessDeckPose exitPose;
    private final Vec3 exitFeet;
    private final float exitYaw;
    private final float sit;

    private HarnessPortalTransfer(ServerSubLevelContainer sourceContainer, ServerSubLevel source,
            ServerSubLevelContainer targetContainer, ServerSubLevel target,
            HarnessDeckPose exitPose, Vec3 exitFeet, float exitYaw, float sit) {
        this.sourceContainer = sourceContainer;
        this.source = source;
        this.targetContainer = targetContainer;
        this.target = target;
        this.exitPose = exitPose;
        this.exitFeet = exitFeet;
        this.exitYaw = exitYaw;
        this.sit = sit;
    }

    public static boolean needsTransfer(Entity entity, DimensionTransition transition) {
        return entity instanceof LivingEntity && HarnessEquipHandler.isTremorsaurus(entity)
                && entity.level() != transition.newLevel()
                && HarnessEquipmentAccess.getData(entity).subLevelId() != null;
    }

    public static @Nullable HarnessPortalTransfer prepare(LivingEntity dinosaur, DimensionTransition transition) {
        ServerLevel destination = transition.newLevel();
        if (!(HarnessSubLevelManager.carriedSubLevel(dinosaur) instanceof ServerSubLevel source)) {
            Speleonautics.LOGGER.warn("[Harness] Portal canceled for dinosaur {} because its deck is unavailable",
                    dinosaur.getUUID());
            return null;
        }
        ServerSubLevelContainer sourceContainer = SubLevelContainer.getContainer(source.getLevel());
        ServerSubLevelContainer targetContainer = SubLevelContainer.getContainer(destination);
        if (sourceContainer == null || targetContainer == null) {
            Speleonautics.LOGGER.warn("[Harness] Portal canceled for deck {} because {} has no Sable container",
                    source.getUniqueId(), destination.dimension().location());
            return null;
        }

        for (Entity entity : source.getLevel().getEntities().getAll()) {
            if (entity.getType().is(SableTags.DESTROY_WITH_SUB_LEVEL) && Sable.HELPER.getContaining(entity) == source) {
                Speleonautics.LOGGER.info("[Harness] Portal transfer blocked for deck {} by active structure {}",
                        source.getUniqueId(), entity.getType().builtInRegistryHolder().key().location());
                return null;
            }
        }

        float yaw = transition.yRot();
        var pose = HarnessSubLevelManager.portalPose(dinosaur, source, transition.pos(), yaw);
        ServerSubLevel target = null;
        try {
            var deck = HarnessTerrainCollision.deckShapes(source);
            loadExitChunks(destination, HarnessTerrainCollision.bounds(deck, pose));
            if (HarnessTerrainCollision.obstructed(destination, deck, pose)
                    || !destination.noCollision(dinosaur, dinosaur.getBoundingBox().move(
                            transition.pos().subtract(dinosaur.position())))) {
                Speleonautics.LOGGER.info("[Harness] Portal exit blocked for deck {} in {} at {}",
                        source.getUniqueId(), destination.dimension().location(), pose.origin());
                return null;
            }

            target = HarnessSubLevelManager.allocate(targetContainer, pose.origin());
            int blocks = copyPlot(source, target);
            HarnessSubLevelManager.finishPlot(targetContainer, target, pose);
            Speleonautics.LOGGER.info("[Harness] Prepared portal transfer {} -> {} from {} to {} ({} blocks)",
                    source.getUniqueId(), target.getUniqueId(), source.getLevel().dimension().location(),
                    destination.dimension().location(), blocks);
            return new HarnessPortalTransfer(sourceContainer, source, targetContainer, target, pose,
                    transition.pos(), yaw, HarnessSeatedCollision.sample(dinosaur).current().sit());
        } catch (RuntimeException exception) {
            HarnessSubLevelManager.discard(targetContainer, target);
            Speleonautics.LOGGER.error("[Harness] Portal transfer failed for deck {} to {} at {}; source retained",
                    source.getUniqueId(), destination.dimension().location(), pose.origin(), exception);
            return null;
        }
    }

    public void finish(@Nullable Entity arrival) {
        if (!(arrival instanceof LivingEntity dinosaur) || arrival.level() != this.target.getLevel()) {
            HarnessSubLevelManager.discard(this.targetContainer, this.target);
            Speleonautics.LOGGER.warn("[Harness] Portal transfer canceled after preparation for deck {}; source retained",
                    this.source.getUniqueId());
            return;
        }

        dinosaur.setYBodyRot(dinosaur.getYRot());
        Vec3 feet = dinosaur.position();
        float yaw = dinosaur.getYRot();
        HarnessDeckPose pose = exitPose.move(feet.subtract(exitFeet))
                .turn(feet, net.minecraft.util.Mth.wrapDegrees(yaw - exitYaw));
        HarnessSubLevelManager.bind(this.targetContainer, this.target, dinosaur, pose, yaw, sit);
        HarnessSubLevelManager.unbind(this.sourceContainer, this.source, dinosaur.getUUID());
        HarnessSubLevelManager.discard(this.sourceContainer, this.source);
        Speleonautics.LOGGER.info("[Harness] Portal transfer committed {} -> {} for dinosaur {} in {}",
                this.source.getUniqueId(), this.target.getUniqueId(), dinosaur.getUUID(),
                dinosaur.level().dimension().location());
    }

    private static void loadExitChunks(ServerLevel destination, AABB bounds) {
        int minX = SectionPos.blockToSectionCoord(bounds.minX - 1);
        int maxX = SectionPos.blockToSectionCoord(bounds.maxX + 1);
        int minZ = SectionPos.blockToSectionCoord(bounds.minZ - 1);
        int maxZ = SectionPos.blockToSectionCoord(bounds.maxZ + 1);
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                destination.getChunk(x, z);
            }
        }
    }

    private static int copyPlot(ServerSubLevel source, ServerSubLevel target) {
        var sourcePlot = source.getPlot();
        var targetPlot = target.getPlot();
        BlockPos offset = targetPlot.getCenterBlock().subtract(sourcePlot.getCenterBlock());
        ServerLevel from = source.getLevel();
        ServerLevel to = target.getLevel();

        // Fill the center first, then add any neighboring chunks occupied by the build.
        targetPlot.newEmptyChunk(targetPlot.getCenterChunk());
        var bounds = sourcePlot.getBoundingBox();
        int copied = 0;
        for (BlockPos pos : BlockPos.betweenClosed(bounds.minX(), bounds.minY(), bounds.minZ(),
                bounds.maxX(), bounds.maxY(), bounds.maxZ())) {
            var state = from.getBlockState(pos);
            if (state.isAir()) {
                continue;
            }
            BlockPos destination = pos.offset(offset);
            ChunkPos chunk = new ChunkPos(destination);
            if (targetPlot.getChunk(targetPlot.toLocal(chunk)) == null) {
                targetPlot.newEmptyChunk(chunk);
            }
            if (!to.setBlock(destination, state, HarnessSubLevelManager.PLACEMENT_FLAGS)) {
                throw new IllegalStateException("Sable rejected " + state + " at " + destination);
            }
            copied++;
        }

        for (var holder : sourcePlot.getLoadedChunks()) {
            LevelChunk sourceChunk = holder.getChunk();
            if (sourceChunk == null) {
                continue;
            }
            for (BlockPos pos : sourceChunk.getBlockEntitiesPos()) {
                BlockEntity blockEntity = sourceChunk.getBlockEntity(pos);
                BlockPos destination = pos.offset(offset);
                if (blockEntity == null) {
                    throw new IllegalStateException("Could not read source block entity at " + pos);
                }
                CompoundTag saved = blockEntity.saveWithFullMetadata(from.registryAccess());
                saved.putInt("x", destination.getX());
                saved.putInt("y", destination.getY());
                saved.putInt("z", destination.getZ());
                BlockEntity copy = BlockEntity.loadStatic(destination, to.getBlockState(destination), saved,
                        to.registryAccess());
                if (copy == null) {
                    throw new IllegalStateException("Could not restore block entity at " + destination);
                }
                to.setBlockEntity(copy);
            }
            long delayOffset = to.getGameTime() - from.getGameTime();
            copyTicks(sourceChunk.getBlockTicks(), to.getBlockTicks(), offset, delayOffset);
            copyTicks(sourceChunk.getFluidTicks(), to.getFluidTicks(), offset, delayOffset);
        }
        return copied;
    }

    private static <T> void copyTicks(TickContainerAccess<T> source, LevelTicks<T> target, BlockPos offset,
            long delayOffset) {
        if (source instanceof LevelChunkTicks<T> chunkTicks) {
            chunkTicks.getAll().forEach(tick -> target.schedule(new ScheduledTick<>(tick.type(), tick.pos().offset(offset),
                    tick.triggerTick() + delayOffset, tick.priority(), tick.subTickOrder())));
        }
    }
}
