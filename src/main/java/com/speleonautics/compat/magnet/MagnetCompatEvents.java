package com.speleonautics.compat.magnet;

import com.speleonautics.Speleonautics;
import dev.ryanhcode.sable.platform.SableEventPlatform;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Speleonautics.MOD_ID)
public final class MagnetCompatEvents {
    private static boolean physicsTickRegistered;

    private MagnetCompatEvents() {
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        if (physicsTickRegistered) {
            return;
        }

        physicsTickRegistered = true;
        SableEventPlatform.INSTANCE.onPhysicsTick(MagnetSubLevelManager::physicsTick);
        Speleonautics.LOGGER.info("Registered magnetic force physics tick for Alex's Caves magnets");
    }

    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }

        if (MagnetSubLevelManager.tryConvert(level, event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        for (ServerLevel level : event.getServer().getAllLevels()) {
            MagnetSubLevelManager.tick(level);
        }
    }
}
