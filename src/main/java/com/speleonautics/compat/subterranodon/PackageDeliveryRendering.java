package com.speleonautics.compat.subterranodon;

import com.mojang.math.Axis;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.logistics.box.PackageRenderer;
import com.speleonautics.Speleonautics;
import com.speleonautics.entities.ModAttachments;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

@EventBusSubscriber(modid = Speleonautics.MOD_ID, value = Dist.CLIENT)
public final class PackageDeliveryRendering {
    private PackageDeliveryRendering() {
    }

    @SubscribeEvent
    public static void renderParcel(RenderLivingEvent.Post<?, ?> event) {
        var bird = event.getEntity();
        if (!bird.hasData(ModAttachments.PACKAGE_DELIVERY)) {
            return;
        }
        var animation = bird.getData(ModAttachments.PACKAGE_DELIVERY);
        float elapsed = animation.elapsed(bird.level().getGameTime(), event.getPartialTick());
        if (animation.box().isEmpty() || elapsed < 0 || elapsed >= PackageDeliveryAnimation.DURATION) {
            return;
        }
        var model = AllPartialModels.PACKAGES.get(BuiltInRegistries.ITEM.getKey(animation.box().getItem()));
        if (model == null) {
            return;
        }
        float progress = elapsed / PackageDeliveryAnimation.DURATION;
        Vec3 position = animation.from().lerp(animation.to(), progress).add(0, 0.35 * Math.sin(Math.PI * progress), 0);
        Vec3 offset = position.subtract(bird.getPosition(event.getPartialTick()));
        var poses = event.getPoseStack();
        poses.pushPose();
        try {
            poses.translate(offset.x, offset.y, offset.z);
            poses.mulPose(Axis.XP.rotationDegrees(35 * progress));
            PackageRenderer.renderBox(bird, 80 * progress, poses, event.getMultiBufferSource(), event.getPackedLight(), model);
        } finally {
            poses.popPose();
        }
    }
}
