package com.speleonautics.incubator.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.speleonautics.Speleonautics;
import com.speleonautics.incubator.IncubatorContent;
import com.speleonautics.incubator.IncubatorDoorBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

@EventBusSubscriber(modid = Speleonautics.MOD_ID, value = Dist.CLIENT)
public final class IncubatorDoorRenderer implements BlockEntityRenderer<IncubatorDoorBlockEntity> {
    private static final ModelResourceLocation MOUNT = model("door_mount");
    private static final ModelResourceLocation HINGED_FRAME = model("door_hinged_frame");
    private static final ModelResourceLocation HINGED_GLASS = model("door_hinged_glass");
    private static final ModelResourceLocation FREE_FRAME = model("door_free_frame");
    private static final ModelResourceLocation FREE_GLASS = model("door_free_glass");

    @SubscribeEvent
    public static void registerModels(ModelEvent.RegisterAdditional event) {
        event.register(MOUNT);
        event.register(HINGED_FRAME);
        event.register(HINGED_GLASS);
        event.register(FREE_FRAME);
        event.register(FREE_GLASS);
    }

    @SubscribeEvent
    public static void registerRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(IncubatorContent.DOOR_ENTITY.get(), context -> new IncubatorDoorRenderer());
    }

    @Override
    public void render(IncubatorDoorBlockEntity door, float partialTick, PoseStack poses,
            MultiBufferSource buffers, int light, int overlay) {
        var level = door.getLevel();
        if (level == null) return;
        var state = level.getBlockState(door.getBlockPos());
        if (!door.isValidBlockState(state)) return;
        Direction facing = state.getValue(BlockStateProperties.FACING);
        var models = Minecraft.getInstance().getModelManager();
        float open = door.openProgress(partialTick);
        float fold = 90 * open * open;
        poses.pushPose();
        poses.translate(0.5, 0.5, 0.5);
        if (facing.getAxis().isHorizontal()) {
            poses.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        } else {
            poses.mulPose(Axis.XP.rotationDegrees(facing == Direction.UP ? -90 : 90));
        }
        // The lower member of a two-high door folds toward the sill.
        if (IncubatorDoorBlockEntity.foldsDown(level, door.getBlockPos(), state)) {
            poses.mulPose(Axis.ZP.rotationDegrees(180));
        }
        poses.translate(-0.5, -0.5, -0.5);

        IncubatorRenderers.renderComponent(models.getModel(MOUNT), poses, buffers, light, overlay, RenderType.cutoutMipped());
        rotateLeaf(poses, 1, 2F / 16, -fold);
        renderLeaf(models, HINGED_FRAME, HINGED_GLASS, poses, buffers, light, overlay);
        rotateLeaf(poses, 0.5F, 1F / 16, 2 * fold);
        renderLeaf(models, FREE_FRAME, FREE_GLASS, poses, buffers, light, overlay);
        poses.popPose();
    }

    private static void rotateLeaf(PoseStack poses, float y, float z, float angle) {
        poses.translate(0, y, z);
        poses.mulPose(Axis.XP.rotationDegrees(angle));
        poses.translate(0, -y, -z);
    }

    private static void renderLeaf(ModelManager models, ModelResourceLocation frame, ModelResourceLocation glass,
            PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        IncubatorRenderers.renderComponent(models.getModel(frame), poses, buffers, light, overlay, RenderType.cutoutMipped());
        IncubatorRenderers.renderComponent(models.getModel(glass), poses, buffers, light, overlay, RenderType.translucent());
    }

    private static ModelResourceLocation model(String name) {
        return ModelResourceLocation.standalone(IncubatorContent.id("block/insulated_glass_panel/" + name));
    }
}
