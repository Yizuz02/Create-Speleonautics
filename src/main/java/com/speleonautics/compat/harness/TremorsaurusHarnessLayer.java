package com.speleonautics.compat.harness;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.speleonautics.Speleonautics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.world.entity.LivingEntity;

public class TremorsaurusHarnessLayer extends RenderLayer<LivingEntity, net.minecraft.client.model.EntityModel<LivingEntity>> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            Speleonautics.MOD_ID, "textures/entity/tremorsaurus_harness.png");
    private final Field bodyField;
    private final Method bodyTransform;
    private final boolean transformAvailable;
    private boolean warned;

    @SuppressWarnings({"unchecked", "rawtypes"})
    public TremorsaurusHarnessLayer(RenderLayerParent<?, ?> parent) {
        super((RenderLayerParent) parent);
        Field resolvedBodyField = null;
        Method resolvedBodyTransform = null;
        boolean resolved = false;
        try {
            resolvedBodyField = this.getParentModel().getClass().getDeclaredField("body");
            resolvedBodyField.setAccessible(true);
            Object body = resolvedBodyField.get(this.getParentModel());
            resolvedBodyTransform = body.getClass().getMethod("translateAndRotate", PoseStack.class);
            resolved = true;
        } catch (ReflectiveOperationException exception) {
            Speleonautics.LOGGER.error("Could not resolve Alex's Caves Tremorsaurus body model", exception);
        }
        this.bodyField = resolvedBodyField;
        this.bodyTransform = resolvedBodyTransform;
        this.transformAvailable = resolved;
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, LivingEntity entity,
            float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw,
            float headPitch) {
        if (!HarnessEquipHandler.isEquipped(entity)) {
            return;
        }
        if (!this.transformAvailable) {
            if (!this.warned) {
                this.warned = true;
                Speleonautics.LOGGER.warn("Harness rendering is disabled because the Tremorsaurus model body was unavailable");
            }
            return;
        }

        poseStack.pushPose();
        try {
            Object body = this.bodyField.get(this.getParentModel());
            this.bodyTransform.invoke(body, poseStack);
            VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
            TremorsaurusHarnessModel.render(poseStack.last(), consumer, packedLight);
        } catch (ReflectiveOperationException exception) {
            if (!this.warned) {
                this.warned = true;
                Speleonautics.LOGGER.error("Could not apply the Tremorsaurus body transform to its harness layer", exception);
            }
        } finally {
            poseStack.popPose();
        }
    }
}
