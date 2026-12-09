package com.speleonautics.incubator.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.speleonautics.Speleonautics;
import com.speleonautics.incubator.HumidityFanBlockEntity;
import com.speleonautics.incubator.IncubatorContent;
import com.speleonautics.incubator.IncubatorStructure;
import com.speleonautics.incubator.RotatingNestBlockEntity;
import java.util.List;
import net.createmod.catnip.platform.NeoForgeCatnipServices;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.RenderTypeHelper;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

@EventBusSubscriber(modid = Speleonautics.MOD_ID, value = Dist.CLIENT)
public final class IncubatorRenderers {
    private static final ModelResourceLocation NEST_TOP =
            ModelResourceLocation.standalone(IncubatorContent.id("block/rotating_nest/top"));
    private static final FluidStack FAN_WATER = new FluidStack(Fluids.WATER, 1);

    @SubscribeEvent
    public static void registerAdditional(ModelEvent.RegisterAdditional event) {
        event.register(NEST_TOP);
    }

    @SubscribeEvent
    public static void wrapEggs(ModelEvent.ModifyBakingResult event) {
        event.getModels().replaceAll((key, model) -> {
            ResourceLocation id = key.id();
            if ("inventory".equals(key.variant())) return model;
            boolean egg = switch (id.getNamespace()) {
                case "alexscaves" -> id.getPath().endsWith("_egg")
                        && switch (id.getPath()) {
                            case "subterranodon_egg", "vallumraptor_egg", "grottoceratops_egg", "tremorsaurus_egg",
                                    "relicheirus_egg", "atlatitan_egg" -> true;
                            default -> false;
                        };
                case Speleonautics.MOD_ID -> id.getPath().startsWith("cooked_") && id.getPath().endsWith("_egg");
                default -> false;
            };
            return egg ? new NestEggModel(model) : model;
        });
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(IncubatorContent.NEST_ENTITY.get(), context -> new NestRenderer());
        event.registerBlockEntityRenderer(IncubatorContent.FAN_ENTITY.get(), context -> IncubatorRenderers::renderFan);
    }

    static void renderComponent(BakedModel model, PoseStack poses, MultiBufferSource buffers,
            int light, int overlay, RenderType layer) {
        Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(poses.last(),
                buffers.getBuffer(RenderTypeHelper.getEntityRenderType(layer, true)),
                null, model, 1, 1, 1, light, overlay, ModelData.EMPTY, layer);
    }

    private static void renderFan(HumidityFanBlockEntity fan, float partialTick, PoseStack poses,
            MultiBufferSource buffers, int light, int overlay) {
        if (fan.getLevel() == null) return;
        Direction outlet = fan.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
        int frontLight = LevelRenderer.getLightColor(fan.getLevel(), fan.getBlockPos().relative(outlet));
        int rearLight = LevelRenderer.getLightColor(fan.getLevel(), fan.getBlockPos().relative(outlet.getOpposite()));
        poses.pushPose();
        poses.translate(0.5, 0.5, 0.5);
        poses.mulPose(Axis.YP.rotationDegrees(180 - outlet.toYRot()));
        poses.translate(-0.5, -0.5, -0.5);

        poses.pushPose();
        poses.translate(0.5, 0.5, 0);
        poses.mulPose(Axis.ZP.rotationDegrees(fan.angle(partialTick)));
        poses.translate(-0.5, -0.5, 0);
        renderComponent(AllPartialModels.ENCASED_FAN_INNER.get(), poses, buffers, frontLight, overlay, RenderType.cutout());
        renderComponent(AllPartialModels.SHAFT_HALF.get(), poses, buffers, rearLight, overlay, RenderType.solid());
        poses.popPose();

        float fill = fan.waterLevel(partialTick);
        if (fill > 0) {
            // Measure the surface against the side windows, with water visible from below as well.
            float surface = Mth.lerp(fill, 5F, 11F) / 16;
            NeoForgeCatnipServices.FLUID_RENDERER.renderFluidBox(FAN_WATER,
                    1.1F / 16, 1.1F / 16, 9.1F / 16, 14.9F / 16, surface, 11.9F / 16,
                    buffers, poses, light, true, true);
        }
        poses.popPose();
    }

    private static final class NestRenderer implements BlockEntityRenderer<RotatingNestBlockEntity> {
        @Override
        public void render(RotatingNestBlockEntity nest, float partialTick, PoseStack poses, MultiBufferSource buffers,
                int light, int overlay) {
            if (nest.getLevel() == null) return;
            var shaft = CachedBuffers.partialFacing(AllPartialModels.SHAFT_HALF, nest.getBlockState(), Direction.DOWN);
            float shaftAngle = KineticBlockEntityRenderer.getAngleForBe(nest, nest.getBlockPos(), Direction.Axis.Y);
            KineticBlockEntityRenderer.kineticRotationTransform(shaft, nest, Direction.Axis.Y, shaftAngle, light)
                    .renderInto(poses, buffers.getBuffer(RenderType.solid()));

            BlockPos eggPos = nest.getBlockPos().above();
            BlockState state = nest.getLevel().getBlockState(eggPos);
            poses.pushPose();
            poses.translate(0.5, 0, 0.5);
            poses.mulPose(Axis.YP.rotationDegrees(nest.angle(partialTick)));
            poses.translate(-0.5, 0, -0.5);
            BakedModel top = Minecraft.getInstance().getModelManager().getModel(NEST_TOP);
            renderComponent(top, poses, buffers, light, overlay, RenderType.cutoutMipped());
            if (IncubatorStructure.isEgg(state)) {
                poses.translate(0, 1, 0);
                renderEgg(state, eggPos, poses, buffers, LevelRenderer.getLightColor(nest.getLevel(), eggPos), overlay);
            }
            poses.popPose();
        }

        @Override
        public AABB getRenderBoundingBox(RotatingNestBlockEntity nest) {
            // The sloped thatch can sweep over five pixels past the edge of the block.
            return new AABB(nest.getBlockPos()).inflate(0.375, 0, 0.375).expandTowards(0, 1, 0);
        }
    }

    private static void renderEgg(BlockState state, BlockPos pos, PoseStack poses, MultiBufferSource buffers,
            int light, int overlay) {
        var dispatcher = Minecraft.getInstance().getBlockRenderer();
        BakedModel model = dispatcher.getBlockModel(state);
        long seed = state.getSeed(pos);
        RandomSource random = RandomSource.create(seed);
        for (RenderType type : model.getRenderTypes(state, random, ModelData.EMPTY)) {
            var target = buffers.getBuffer(RenderTypeHelper.getEntityRenderType(type, false));
            for (Direction face : Direction.values()) {
                random.setSeed(seed);
                drawQuads(poses, target, model.getQuads(state, face, random, ModelData.EMPTY, type), light, overlay);
            }
            random.setSeed(seed);
            drawQuads(poses, target, model.getQuads(state, null, random, ModelData.EMPTY, type), light, overlay);
        }
    }

    private static void drawQuads(PoseStack poses, com.mojang.blaze3d.vertex.VertexConsumer target,
            List<BakedQuad> quads, int light, int overlay) {
        for (BakedQuad quad : quads) {
            target.putBulkData(poses.last(), quad, 1, 1, 1, 1, light, overlay);
        }
    }

    private static final class NestEggModel extends BakedModelWrapper<BakedModel> {
        private static final ModelProperty<Boolean> NEST_RENDERED = new ModelProperty<>();

        NestEggModel(BakedModel original) {
            super(original);
        }

        @Override
        public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
            ModelData original = super.getModelData(level, pos, state, data);
            return level.getBlockState(pos.below()).is(IncubatorContent.NEST.get())
                    ? original.derive().with(NEST_RENDERED, true).build() : original;
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random,
                ModelData data, @Nullable RenderType renderType) {
            if (data.has(NEST_RENDERED)) return List.of();
            return super.getQuads(state, side, random, data, renderType);
        }
    }

    private IncubatorRenderers() {}
}
