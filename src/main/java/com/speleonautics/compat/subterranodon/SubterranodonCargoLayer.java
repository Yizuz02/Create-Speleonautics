package com.speleonautics.compat.subterranodon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.speleonautics.Speleonautics;
import com.speleonautics.blocks.ModBlocks;
import com.speleonautics.entities.ModAttachments;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;

final class SubterranodonCargoLayer extends RenderLayer<LivingEntity, EntityModel<LivingEntity>> {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(Speleonautics.MOD_ID, "subterranodon_aviator_cap"), "main");
    private static final ResourceLocation GOGGLES_TEXTURE = ResourceLocation.fromNamespaceAndPath("aeronautics",
            "textures/models/armor/aviators_goggles_layer_1.png");
    private final ModelPart cap;
    private final Object body;
    private final Object neck;
    private final Object head;
    private final Method applyAnimation;
    private boolean unavailable;

    SubterranodonCargoLayer(RenderLayerParent<LivingEntity, EntityModel<LivingEntity>> renderer, ModelPart model)
            throws ReflectiveOperationException {
        super(renderer);
        this.cap = model.getChild("cap");
        this.body = part("body");
        this.neck = part("neck");
        this.head = part("head");
        this.applyAnimation = this.body.getClass().getMethod("translateAndRotate", PoseStack.class);
    }

    private Object part(String name) throws ReflectiveOperationException {
        Field field = this.getParentModel().getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(this.getParentModel());
    }

    static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("cap", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F, new CubeDeformation(0.10F))
                .texOffs(32, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F, new CubeDeformation(0.45F)),
                PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public void render(PoseStack poses, MultiBufferSource buffers, int light, LivingEntity bird, float limbSwing,
            float limbSwingAmount, float partialTick, float age, float yaw, float pitch) {
        if (this.unavailable) {
            return;
        }
        SubterranodonCargo cargo = bird.hasData(ModAttachments.SUBTERRANODON_CARGO)
                ? bird.getData(ModAttachments.SUBTERRANODON_CARGO) : null;
        boolean goggles = cargo != null && !cargo.getItem(SubterranodonCargo.GOGGLES).isEmpty();
        boolean barrel = cargo != null && !cargo.getItem(SubterranodonCargo.BARREL).isEmpty();
        boolean harness = !ThrusterFlight.harness(bird).isEmpty();
        if (!goggles && !barrel && !harness) {
            return;
        }
        poses.pushPose();
        try {
            PoseStack bodyPose = new PoseStack();
            this.applyAnimation.invoke(this.body, bodyPose);
            poses.mulPose(bodyPose.last().pose());
            if (harness) {
                if (ThrusterFlight.output(bird).active()) {
                    ThrusterClientEffects.updateBodyPose(bird, bodyPose.last().pose());
                }
                renderHarness(poses, buffers, light);
            }
            if (barrel) {
                poses.pushPose();
                try {
                    poses.translate(-0.20, 0.36, -0.16);
                    poses.scale(0.40F, 0.40F, 0.40F);
                    float elapsed = bird.hasData(ModAttachments.PACKAGE_DELIVERY)
                            ? bird.getData(ModAttachments.PACKAGE_DELIVERY).elapsed(bird.level().getGameTime(), partialTick)
                            : PackageDeliveryAnimation.DURATION;
                    boolean releasing = elapsed >= 0 && elapsed < PackageDeliveryAnimation.DURATION;
                    if (releasing) {
                        float tilt = (float) Math.sin(Math.PI * elapsed / PackageDeliveryAnimation.DURATION);
                        poses.translate(0.5, 0.5, 0.5);
                        poses.mulPose(Axis.XP.rotationDegrees(22 * tilt));
                        poses.translate(-0.5, -0.5, -0.5);
                    }
                    var state = Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.DOWN)
                            .setValue(BarrelBlock.OPEN, releasing && elapsed < 9);
                    Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state,
                            poses, buffers, light, OverlayTexture.NO_OVERLAY);
                } finally {
                    poses.popPose();
                }
            }
            if (goggles) {
                this.applyAnimation.invoke(this.neck, poses);
                this.applyAnimation.invoke(this.head, poses);
                poses.translate(0.0, 0.005, -0.23);
                poses.scale(0.82F, 0.82F, 1.14F);
                this.cap.render(poses, buffers.getBuffer(RenderType.entityCutoutNoCull(GOGGLES_TEXTURE)),
                        light, OverlayTexture.NO_OVERLAY);
            }
        } catch (ReflectiveOperationException exception) {
            this.unavailable = true;
            Speleonautics.LOGGER.error("[Subterranodon] Could not animate cargo equipment", exception);
        } finally {
            poses.popPose();
        }
    }

    private static void renderHarness(PoseStack poses, MultiBufferSource buffers, int light) {
        poses.pushPose();
        try {
            var mount = ThrusterExhaust.HARNESS_MOUNT;
            poses.translate(mount.x, mount.y, mount.z);
            poses.mulPose(Axis.ZP.rotationDegrees(180));
            poses.translate(-0.5, -0.5, -0.5);
            var state = ModBlocks.THRUSTER_HARNESS.get().defaultBlockState();
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state,
                    poses, buffers, light, OverlayTexture.NO_OVERLAY);
        } finally {
            poses.popPose();
        }
    }
}
