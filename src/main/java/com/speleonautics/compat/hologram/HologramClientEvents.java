package com.speleonautics.compat.hologram;

import com.speleonautics.Speleonautics;
import com.speleonautics.entities.ModEntities;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = Speleonautics.MOD_ID, value = Dist.CLIENT)
public final class HologramClientEvents {
    private HologramClientEvents() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(
                ModEntities.HOLOGRAM_STRUCTURE.get(),
                HologramStructureRenderer::new);
    }
}
