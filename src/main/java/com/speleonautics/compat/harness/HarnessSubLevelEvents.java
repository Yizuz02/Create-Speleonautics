package com.speleonautics.compat.harness;

import com.speleonautics.Speleonautics;
import dev.ryanhcode.sable.platform.SableEventPlatform;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.entity.EntityEvent;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

@EventBusSubscriber(modid = Speleonautics.MOD_ID)
public final class HarnessSubLevelEvents {
    private static boolean physicsTickRegistered;

    private HarnessSubLevelEvents() {
    }

    @SubscribeEvent
    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
        HarnessSubLevelManager.registerTicketType();
        if (!physicsTickRegistered) {
            SableEventPlatform.INSTANCE.onPostPhysicsTick(HarnessSubLevelManager::physicsTick);
            physicsTickRegistered = true;
            Speleonautics.LOGGER.info("[Harness] Registered Sable physics updates");
        }
    }

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof LivingEntity dinosaur && HarnessEquipHandler.isTremorsaurus(dinosaur)) {
            if (dinosaur.level() instanceof ServerLevel level) {
                HarnessSubLevelManager.tick(level, dinosaur);
            } else if (dinosaur.level().isClientSide) {
                HarnessSeatedCollision.refresh(dinosaur);
            }
        }
    }

    @SubscribeEvent
    public static void onSize(EntityEvent.Size event) {
        HarnessSeatedCollision.onSize(event);
    }

    @SubscribeEvent
    public static void onMount(EntityMountEvent event) {
        if (event.isMounting() && event.getEntityMounting() instanceof Player
                && event.getEntityBeingMounted() instanceof LivingEntity dinosaur
                && HarnessEquipHandler.isTremorsaurus(dinosaur) && !HarnessSubLevelManager.canMount(dinosaur)) {
            event.setCanceled(true);
        }
    }
}
