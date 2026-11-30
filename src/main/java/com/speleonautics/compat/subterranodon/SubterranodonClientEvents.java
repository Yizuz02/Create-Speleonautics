package com.speleonautics.compat.subterranodon;

import com.speleonautics.Speleonautics;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = Speleonautics.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class SubterranodonClientEvents {
    private SubterranodonClientEvents() {
    }

    @SubscribeEvent
    public static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(SubterranodonCargoLayer.LAYER, SubterranodonCargoLayer::createLayer);
    }

    @SubscribeEvent
    public static void addLayer(EntityRenderersEvent.AddLayers event) {
        for (var type : event.getEntityTypes()) {
            if (type.builtInRegistryHolder().key().location().equals(SubterranodonCargo.SPECIES)
                    && event.getRenderer(type) instanceof LivingEntityRenderer<?, ?> renderer) {
                addCargoLayer(renderer, event.getEntityModels().bakeLayer(SubterranodonCargoLayer.LAYER));
                return;
            }
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void addCargoLayer(LivingEntityRenderer<?, ?> renderer, ModelPart cap) {
        try {
            ((LivingEntityRenderer) renderer).addLayer(new SubterranodonCargoLayer((LivingEntityRenderer) renderer, cap));
        } catch (ReflectiveOperationException exception) {
            Speleonautics.LOGGER.error("[Subterranodon] Could not attach the cargo renderer to the Alex's Caves model", exception);
        }
    }
}
