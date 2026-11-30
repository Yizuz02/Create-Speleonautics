package com.speleonautics.compat.subterranodon;

import com.speleonautics.Speleonautics;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public final class FallingPayload {
    private static final String DATA = "speleonautics:airdrop";
    private static final String RELEASED_BY = "released_by";
    private static final int BLOCK_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private FallingPayload() {
    }

    static boolean occupiesReleaseSpace(ServerLevel level, Vec3 origin) {
        var bounds = new BoundingBox3d(AABB.ofSize(origin, 1.12, 1.12, 1.12));
        for (var subLevel : Sable.HELPER.getAllIntersecting(level, bounds)) {
            if (subLevel instanceof ServerSubLevel server && server.getUserDataTag() != null
                    && server.getUserDataTag().contains(DATA)) {
                return true;
            }
        }
        return false;
    }

    public static boolean wasReleasedBy(SubLevel subLevel, Entity entity) {
        if (!(subLevel instanceof ServerSubLevel server)) {
            return false;
        }
        CompoundTag tag = server.getUserDataTag();
        if (tag == null || !tag.contains(DATA, Tag.TAG_COMPOUND)) {
            return false;
        }
        CompoundTag info = tag.getCompound(DATA);
        return info.hasUUID(RELEASED_BY) && info.getUUID(RELEASED_BY).equals(entity.getUUID());
    }

    static boolean spawn(ServerLevel level, Vec3 origin, ItemStack payload, UUID birdId, ServerPlayer owner,
            @Nullable Entity target) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null || !(payload.getItem() instanceof BlockItem blockItem) || !level.hasChunkAt(BlockPos.containing(origin))
                || !level.noBlockCollision(null, AABB.ofSize(origin, 1, 1, 1))) {
            return false;
        }

        Pose3d spawnPose = new Pose3d();
        spawnPose.position().set(origin.x, origin.y, origin.z);
        ServerSubLevel drop = null;
        try {
            drop = (ServerSubLevel) container.allocateNewSubLevel(spawnPose);
            var plot = drop.getPlot();
            plot.newEmptyChunk(plot.getCenterChunk());
            BlockPos block = plot.getCenterBlock();
            if (!level.setBlock(block, blockItem.getBlock().defaultBlockState(), BLOCK_FLAGS)) {
                throw new IllegalStateException("Sable rejected the payload at " + block);
            }
            plot.updateBoundingBox();
            drop.buildMassTracker();
            drop.updateMergedMassData(1.0F);
            var pipeline = container.physicsSystem().getPipeline();
            pipeline.onStatsChanged(drop);

            RigidBodyHandle handle = RigidBodyHandle.of(drop);
            var pivot = drop.getMassTracker().getCenterOfMass();
            if (handle == null || !handle.isValid() || pivot == null || !pivot.isFinite()) {
                throw new IllegalStateException("No Sable rigid body for " + payload);
            }
            Pose3d pose = drop.logicalPose();
            pose.rotationPoint().set(pivot);
            pose.position().set(origin.x, origin.y, origin.z)
                    .add(pivot.x() - block.getX() - 0.5, pivot.y() - block.getY() - 0.5, pivot.z() - block.getZ() - 0.5);
            handle.teleport(pose.position(), pose.orientation());
            pipeline.resetVelocity(drop);
            drop.updateBoundingBox();
            drop.updateLastPose();

            CompoundTag info = new CompoundTag();
            info.putUUID(RELEASED_BY, birdId);
            info.putUUID("owner", owner.getUUID());
            if (target != null) {
                info.putUUID("target", target.getUUID());
            }
            info.putLong("released", level.getGameTime());
            CompoundTag tag = new CompoundTag();
            tag.put(DATA, info);
            drop.setUserDataTag(tag);
            DeliveryChunkTickets.holdPayload(level, origin, drop.getUniqueId());
            Speleonautics.LOGGER.info("[Subterranodon] {} released {} as Sable sublevel {} at {}",
                    birdId, payload.getItem().builtInRegistryHolder().key().location(), drop.getUniqueId(), origin);
            return true;
        } catch (RuntimeException exception) {
            if (drop != null) {
                container.removeSubLevel(drop, SubLevelRemovalReason.REMOVED);
            }
            Speleonautics.LOGGER.error("[Subterranodon] Failed to create a falling payload at {}", origin, exception);
            return false;
        }
    }

    static void tick(ServerLevel level) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            return;
        }
        var finished = new ArrayList<ServerSubLevel>();
        for (ServerSubLevel drop : container.getAllSubLevels()) {
            CompoundTag tag = drop.getUserDataTag();
            if (drop.isRemoved() || tag == null || !tag.contains(DATA)) {
                continue;
            }
            if (handleImpact(level, drop, tag.getCompound(DATA))) {
                finished.add(drop);
            }
        }
        for (ServerSubLevel drop : finished) {
            container.removeSubLevel(drop, SubLevelRemovalReason.REMOVED);
        }
    }

    private static boolean handleImpact(ServerLevel level, ServerSubLevel drop, CompoundTag info) {
        BlockPos block = drop.getPlot().getCenterBlock();
        Block payload = level.getBlockState(block).getBlock();
        if (payload == Blocks.AIR) {
            return true;
        }
        AABB bounds = new BoundingBox3d(new AABB(block)).transform(drop.logicalPose()).toMojang();
        Vec3 center = bounds.getCenter();
        Entity target = info.hasUUID("target") ? level.getEntity(info.getUUID("target")) : null;
        if (target != null && target.isAlive() && target.getBoundingBox().intersects(bounds)) {
            return prime(level, drop, info, payload, center.x, bounds.minY, center.z);
        }

        boolean grounded = level.getBlockCollisions(null, bounds.inflate(0.04).expandTowards(0, -0.12, 0))
                .iterator().hasNext();
        long age = level.getGameTime() - info.getLong("released");
        RigidBodyHandle handle = RigidBodyHandle.of(drop);
        boolean settled = age > 12 && handle != null && handle.isValid() && handle.getLinearVelocity().lengthSquared() < 0.01;
        if (grounded || settled) {
            return prime(level, drop, info, payload, center.x, bounds.minY + 0.08, center.z);
        }
        if (age > 200 || bounds.minY < level.getMinBuildHeight() - 2) {
            Vec3 recovery = new Vec3(center.x, Math.clamp(center.y, level.getMinBuildHeight() + 1,
                    level.getMaxBuildHeight() - 1), center.z);
            if (level.addFreshEntity(new ItemEntity(level, recovery.x, recovery.y, recovery.z, new ItemStack(payload)))) {
                Speleonautics.LOGGER.warn("[Subterranodon] Recovered payload {} as an item at {} after no impact",
                        drop.getUniqueId(), recovery);
                return true;
            }
        }
        return false;
    }

    private static boolean prime(ServerLevel level, ServerSubLevel drop, CompoundTag info, Block payload,
            double x, double y, double z) {
        Entity primed;
        if (payload == Blocks.TNT) {
            ServerPlayer owner = info.hasUUID("owner") ? level.getServer().getPlayerList().getPlayer(info.getUUID("owner")) : null;
            primed = new PrimedTnt(level, x, y, z, owner);
        } else if (BuiltInRegistries.BLOCK.getKey(payload).equals(SubterranodonCargo.NUCLEAR_BOMB)) {
            primed = BuiltInRegistries.ENTITY_TYPE.getOptional(SubterranodonCargo.NUCLEAR_BOMB)
                    .map(type -> type.create(level)).orElse(null);
            if (primed == null) {
                return false;
            }
            primed.moveTo(x, y, z);
        } else {
            return false;
        }
        primed.setDeltaMovement(Vec3.ZERO);
        if (!level.addFreshEntity(primed)) {
            return false;
        }
        DeliveryChunkTickets.holdPayload(level, new Vec3(x, y, z), drop.getUniqueId());
        level.playSound(null, x, y, z, SoundEvents.TNT_PRIMED, SoundSource.BLOCKS, 1.0F, 1.0F);
        Speleonautics.LOGGER.info("[Subterranodon] Primed {} from payload {} at ({}, {}, {})",
                BuiltInRegistries.BLOCK.getKey(payload), drop.getUniqueId(), x, y, z);
        return true;
    }
}
