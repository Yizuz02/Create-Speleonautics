package com.speleonautics.compat.hologram;

import com.speleonautics.Speleonautics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * An entity that only ever exists inside Alex's Caves' hologram projector display cache.
 *
 * <p>It extends {@link LivingEntity} because Alex's Caves renders projected holograms through
 * {@code NotorRenderer.renderEntityInHologram}, which only draws entities matching
 * {@code instanceof LivingEntity}. The blocks are drawn by {@link HologramStructureModel}.
 */
public class HologramStructureEntity extends PathfinderMob {
    public static final String STRUCTURE_KEY = "Structure";

    @Nullable
    private HologramStructure structure;

    public HologramStructureEntity(EntityType<? extends HologramStructureEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
        this.setInvulnerable(true);
        this.setSilent(true);
        this.setPersistenceRequired();
    }

    @Nullable
    public HologramStructure getStructure() {
        return this.structure;
    }

    public void setStructure(@Nullable HologramStructure structure) {
        this.structure = structure;
    }

    /** Representative size of the captured structure, used by Alex's Caves to size its light beam. */
    public float structureWidth() {
        return this.structure == null ? 1.0F : Math.max(0.5F, this.structure.scaledWidth());
    }

    public float structureHeight() {
        return this.structure == null ? 1.0F : Math.max(0.5F, this.structure.scaledHeight());
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.structure != null) {
            tag.put(STRUCTURE_KEY, this.structure.save());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains(STRUCTURE_KEY, CompoundTag.TAG_COMPOUND)) {
            this.structure = HologramStructure.load(
                    tag.getCompound(STRUCTURE_KEY),
                    this.level().registryAccess());
        } else {
            this.structure = null;
        }
    }

    @Override
    protected void registerGoals() {
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canBeCollidedWith() {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }
}
