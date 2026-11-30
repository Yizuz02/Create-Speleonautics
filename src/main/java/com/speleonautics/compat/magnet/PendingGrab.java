package com.speleonautics.compat.magnet;

import com.speleonautics.Speleonautics;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

final class PendingGrab {
    private final ResourceKey<Level> dimension;
    private final BlockPos anchor;
    private final List<BlockRecord> blocks;

    private record BlockRecord(BlockPos pos, BlockState state, @Nullable CompoundTag blockEntityTag) {
    }

    private PendingGrab(ResourceKey<Level> dimension, BlockPos anchor, List<BlockRecord> blocks) {
        this.dimension = dimension;
        this.anchor = anchor;
        this.blocks = blocks;
    }

    static @Nullable PendingGrab parse(ServerLevel level, Entity entity) {
        final BlockPos anchor = BlockPos.containing(entity.position());

        try {
            final CompoundTag root = entity.saveWithoutId(new CompoundTag());
            if (!root.contains("BlockDataContainer", Tag.TAG_COMPOUND)) {
                return null;
            }

            final ListTag list = root.getCompound("BlockDataContainer").getList("BlockData", Tag.TAG_COMPOUND);
            if (list.isEmpty()) {
                return null;
            }

            final List<BlockRecord> blocks = new ArrayList<>(list.size());
            for (int i = 0; i < list.size(); i++) {
                final CompoundTag entry = list.getCompound(i);
                final BlockState state = NbtUtils.readBlockState(
                        level.holderLookup(Registries.BLOCK),
                        entry.getCompound("BlockState"));
                final BlockPos pos = anchor.offset(
                        entry.getInt("OffsetX"),
                        entry.getInt("OffsetY"),
                        entry.getInt("OffsetZ"));
                final CompoundTag blockEntityTag = entry.contains("BlockData", Tag.TAG_COMPOUND)
                        ? entry.getCompound("BlockData").copy()
                        : null;
                blocks.add(new BlockRecord(pos, state, blockEntityTag));
            }

            return new PendingGrab(level.dimension(), anchor, blocks);
        } catch (Exception exception) {
            Speleonautics.LOGGER.warn("Could not read the block data of a moving metal block entity", exception);
            return null;
        }
    }

    boolean matches(ServerLevel level) {
        return this.dimension.equals(level.dimension());
    }

    BlockPos anchor() {
        return this.anchor;
    }

    boolean isReady(ServerLevel level) {
        for (BlockRecord record : this.blocks) {
            if (!level.isLoaded(record.pos())) {
                return false;
            }
        }
        return true;
    }

    void restoreAndAssemble(ServerLevel level) {
        final List<BlockRecord> ordered = new ArrayList<>(this.blocks);
        ordered.sort(Comparator.comparingInt(record -> record.pos().getY()));

        for (BlockRecord record : ordered) {
            level.setBlock(record.pos(), record.state(), Block.UPDATE_ALL);

            if (record.blockEntityTag() != null && record.state().hasBlockEntity()) {
                final BlockEntity blockEntity = level.getBlockEntity(record.pos());
                if (blockEntity != null) {
                    blockEntity.loadWithComponents(record.blockEntityTag().copy(), level.registryAccess());
                    blockEntity.setChanged();
                }
            }
        }

        final List<BlockPos> positions = new ArrayList<>(this.blocks.size());
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;

        for (BlockRecord record : this.blocks) {
            final BlockPos pos = record.pos();
            positions.add(pos);
            minX = Math.min(minX, pos.getX());
            minY = Math.min(minY, pos.getY());
            minZ = Math.min(minZ, pos.getZ());
            maxX = Math.max(maxX, pos.getX());
            maxY = Math.max(maxY, pos.getY());
            maxZ = Math.max(maxZ, pos.getZ());
        }

        final dev.ryanhcode.sable.companion.math.BoundingBox3i bounds =
                new dev.ryanhcode.sable.companion.math.BoundingBox3i(minX, minY, minZ, maxX, maxY, maxZ);
        final dev.ryanhcode.sable.sublevel.ServerSubLevel subLevel =
                dev.ryanhcode.sable.api.SubLevelAssemblyHelper.assembleBlocks(level, this.anchor, positions, bounds);

        Speleonautics.LOGGER.info(
                "Converted a magnet grab at {} into Sable sub-level {} ({} blocks)",
                this.anchor,
                subLevel.getUniqueId(),
                positions.size());
    }
}
