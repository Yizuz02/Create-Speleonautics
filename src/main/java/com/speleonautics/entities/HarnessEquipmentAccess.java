package com.speleonautics.entities;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

public final class HarnessEquipmentAccess {
    private HarnessEquipmentAccess() {
    }

    public static ItemStack get(Entity entity) {
        return entity.getData(ModAttachments.HARNESS_EQUIPMENT.get()).stack().copy();
    }

    public static HarnessEquipment getData(Entity entity) {
        return entity.getData(ModAttachments.HARNESS_EQUIPMENT.get());
    }

    public static void set(Entity entity, ItemStack stack) {
        setData(entity, getData(entity).withStack(stack));
    }

    public static void setStackPreservingSubLevel(Entity entity, ItemStack stack) {
        HarnessEquipment current = getData(entity);
        setData(entity, current.withStackAndSubLevel(stack, current.dimension(), current.subLevelId()));
    }

    public static void setData(Entity entity, HarnessEquipment data) {
        entity.setData(ModAttachments.HARNESS_EQUIPMENT.get(), data);
    }

    public static void setStackAndSubLevel(Entity entity, ItemStack stack,
            net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension, java.util.UUID id) {
        setData(entity, getData(entity).withStackAndSubLevel(stack, dimension, id));
    }
}
