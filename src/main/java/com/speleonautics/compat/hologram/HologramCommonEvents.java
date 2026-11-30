package com.speleonautics.compat.hologram;

import com.speleonautics.Speleonautics;
import com.speleonautics.entities.ModEntities;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;

@EventBusSubscriber(modid = Speleonautics.MOD_ID)
public final class HologramCommonEvents {
    private HologramCommonEvents() {
    }

    @SubscribeEvent
    public static void registerAttributes(EntityAttributeCreationEvent event) {
        // PathfinderMob builds a GroundPathNavigation in its constructor, which needs FOLLOW_RANGE,
        // so the mob attribute set is required rather than the bare living one.
        event.put(
                ModEntities.HOLOGRAM_STRUCTURE.get(),
                Mob.createMobAttributes()
                        .add(Attributes.MOVEMENT_SPEED, 0.0)
                        .build());
    }
}
