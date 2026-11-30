package com.speleonautics.compat.hologram;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A static snapshot of a Sable sub-level's blocks, stored relative to a corner so it can be
 * rendered as a hologram.
 */
public final class HologramStructure {
    private static final String PALETTE_KEY = "Palette";
    private static final String BLOCKS_KEY = "Blocks";
    private static final String SIZE_KEY = "Size";
    private static final String SCALE_KEY = "Scale";

    private final List<BlockState> palette;
    private final List<BlockPos> blocks;
    /** Block entity data per block, parallel to {@link #blocks}. Entries are null when the block has none. */
    private final List<CompoundTag> blockEntityData;
    private final int sizeX;
    private final int sizeY;
    private final int sizeZ;
    private final float scale;

    public HologramStructure(
            List<BlockState> palette,
            List<BlockPos> blocks,
            List<CompoundTag> blockEntityData,
            int sizeX,
            int sizeY,
            int sizeZ,
            float scale) {
        this.palette = palette;
        this.blocks = blocks;
        this.blockEntityData = blockEntityData;
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
        this.scale = scale;
    }

    public List<BlockState> palette() {
        return this.palette;
    }

    public List<BlockPos> blocks() {
        return this.blocks;
    }

    public @Nullable CompoundTag blockEntityData(int index) {
        return index >= 0 && index < this.blockEntityData.size() ? this.blockEntityData.get(index) : null;
    }

    public int sizeX() {
        return this.sizeX;
    }

    public int sizeY() {
        return this.sizeY;
    }

    public int sizeZ() {
        return this.sizeZ;
    }

    public float scale() {
        return this.scale;
    }

    public float scaledWidth() {
        return this.sizeX * this.scale;
    }

    public float scaledHeight() {
        return this.sizeY * this.scale;
    }

    public float scaledDepth() {
        return this.sizeZ * this.scale;
    }

    /** Offset applied so the structure is centred horizontally and sits on the hologram origin. */
    public Vec3 centerOffset() {
        return new Vec3(-this.scaledWidth() / 2.0, 0.0, -this.scaledDepth() / 2.0);
    }

    public CompoundTag save() {
        final CompoundTag tag = new CompoundTag();

        final ListTag paletteTag = new ListTag();
        for (BlockState state : this.palette) {
            paletteTag.add(NbtUtils.writeBlockState(state));
        }
        tag.put(PALETTE_KEY, paletteTag);

        final ListTag blocksTag = new ListTag();
        for (int i = 0; i < this.blocks.size(); i++) {
            final BlockPos pos = this.blocks.get(i);
            final CompoundTag entry = new CompoundTag();
            entry.putInt("X", pos.getX());
            entry.putInt("Y", pos.getY());
            entry.putInt("Z", pos.getZ());

            final CompoundTag data = this.blockEntityData(i);
            if (data != null) {
                entry.put("BlockEntity", data);
            }

            blocksTag.add(entry);
        }
        tag.put(BLOCKS_KEY, blocksTag);

        final CompoundTag sizeTag = new CompoundTag();
        sizeTag.putInt("X", this.sizeX);
        sizeTag.putInt("Y", this.sizeY);
        sizeTag.putInt("Z", this.sizeZ);
        tag.put(SIZE_KEY, sizeTag);

        tag.putFloat(SCALE_KEY, this.scale);
        return tag;
    }

    public static @Nullable HologramStructure load(CompoundTag tag, HolderLookup.Provider registries) {
        if (!tag.contains(PALETTE_KEY, Tag.TAG_LIST) || !tag.contains(BLOCKS_KEY, Tag.TAG_LIST)) {
            return null;
        }

        final ListTag paletteTag = tag.getList(PALETTE_KEY, Tag.TAG_COMPOUND);
        final List<BlockState> palette = new ArrayList<>(paletteTag.size());
        for (int i = 0; i < paletteTag.size(); i++) {
            palette.add(NbtUtils.readBlockState(
                    registries.lookupOrThrow(Registries.BLOCK),
                    paletteTag.getCompound(i)));
        }

        final ListTag blocksTag = tag.getList(BLOCKS_KEY, Tag.TAG_COMPOUND);
        final List<BlockPos> blocks = new ArrayList<>(blocksTag.size());
        final List<CompoundTag> blockEntityData = new ArrayList<>(blocksTag.size());

        for (int i = 0; i < blocksTag.size(); i++) {
            final CompoundTag entry = blocksTag.getCompound(i);
            blocks.add(new BlockPos(entry.getInt("X"), entry.getInt("Y"), entry.getInt("Z")));
            blockEntityData.add(entry.contains("BlockEntity", Tag.TAG_COMPOUND)
                    ? entry.getCompound("BlockEntity")
                    : null);
        }

        if (palette.isEmpty() || blocks.isEmpty()) {
            return null;
        }

        final CompoundTag sizeTag = tag.getCompound(SIZE_KEY);
        final int sizeX = Math.max(1, sizeTag.getInt("X"));
        final int sizeY = Math.max(1, sizeTag.getInt("Y"));
        final int sizeZ = Math.max(1, sizeTag.getInt("Z"));
        final float scale = tag.contains(SCALE_KEY, Tag.TAG_FLOAT) ? tag.getFloat(SCALE_KEY) : 1.0F;

        return new HologramStructure(palette, blocks, blockEntityData, sizeX, sizeY, sizeZ, scale);
    }
}
