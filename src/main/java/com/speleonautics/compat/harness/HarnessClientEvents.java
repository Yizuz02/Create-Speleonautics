package com.speleonautics.compat.harness;

import com.speleonautics.Speleonautics;
import com.speleonautics.menu.HarnessIdentity;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.model.geom.ModelPart;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = Speleonautics.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class HarnessClientEvents {
    private HarnessClientEvents() {
    }

    @SubscribeEvent
    public static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(TremorsaurusHarnessLayer.LAYER, TremorsaurusHarnessModel::createLayer);
    }

    @SubscribeEvent
    public static void addLayer(EntityRenderersEvent.AddLayers event) {
        for (var entityType : event.getEntityTypes()) {
            if (!entityType.builtInRegistryHolder().key().location().equals(HarnessIdentity.TREMORSAURUS)) {
                continue;
            }
            EntityRenderer<?> renderer = event.getRenderer(entityType);
            if (!(renderer instanceof LivingEntityRenderer<?, ?> livingRenderer)) {
                Speleonautics.LOGGER.warn("Alex's Caves Tremorsaurus renderer is not a living renderer; harness layer was not added");
                return;
            }
            ModelPart model = event.getEntityModels().bakeLayer(TremorsaurusHarnessLayer.LAYER);
            addTypedLayer(livingRenderer, model);
            return;
        }
        Speleonautics.LOGGER.warn("Could not find Alex's Caves Tremorsaurus renderer; harness layer was not added");
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void addTypedLayer(LivingEntityRenderer<?, ?> renderer, ModelPart model) {
        ((LivingEntityRenderer) renderer).addLayer(new TremorsaurusHarnessLayer(renderer, model));
    }
}
