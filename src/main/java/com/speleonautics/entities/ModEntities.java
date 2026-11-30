package com.speleonautics.entities;

import com.speleonautics.Speleonautics;
import com.speleonautics.compat.hologram.HologramStructureEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, Speleonautics.MOD_ID);
    public static final ResourceLocation HOLOGRAM_STRUCTURE_ID =
            ResourceLocation.fromNamespaceAndPath(Speleonautics.MOD_ID, "hologram_structure");
    public static final DeferredHolder<EntityType<?>, EntityType<HologramStructureEntity>> HOLOGRAM_STRUCTURE =
            ENTITY_TYPES.register("hologram_structure", () -> EntityType.Builder
                    .of(HologramStructureEntity::new, MobCategory.MISC)
                    .sized(1.0F, 1.0F)
                    .noSummon()
                    .clientTrackingRange(10)
                    .build(HOLOGRAM_STRUCTURE_ID.toString()));

    private ModEntities() {
    }
}
