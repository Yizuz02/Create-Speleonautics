package com.speleonautics.compat.hologram;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.speleonautics.Speleonautics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Draws a captured structure block-by-block into whatever {@link VertexConsumer} it is given.
 *
 * <p>Alex's Caves passes its own hologram {@link RenderType} consumer here, so the blocks inherit the
 * vanilla hologram look (shader pass, translucency) without us depending on any Alex's Caves class.
 * Block entity geometry is drawn through {@link HologramRenderTypes} instead, which targets the same
 * framebuffer so it receives the identical post effect.
 */
public class HologramStructureModel extends EntityModel<HologramStructureEntity> {
    private final RandomSource random = RandomSource.create();

    private HologramStructureEntity currentEntity;
    private boolean loggedOnce;
    private boolean loggedFailure;

    public HologramStructureModel() {
        super(RenderType::entityCutoutNoCull);
    }

    @Override
    public void setupAnim(
            HologramStructureEntity entity,
            float limbSwing,
            float limbSwingAmount,
            float ageInTicks,
            float netHeadYaw,
            float headPitch) {
        this.currentEntity = entity;
    }

    @Override
    public void renderToBuffer(
            PoseStack poseStack,
            VertexConsumer consumer,
            int packedLight,
            int packedOverlay,
            int color) {
        final HologramStructureEntity entity = this.currentEntity;
        if (entity == null) {
            return;
        }

        final HologramStructure structure = entity.getStructure();
        if (structure == null || structure.blocks().isEmpty()) {
            return;
        }

        final BlockRenderDispatcher dispatcher = Minecraft.getInstance().getBlockRenderer();
        final float scale = structure.scale();
        final float offsetX = -structure.scaledWidth() / 2.0F;
        final float offsetZ = -structure.scaledDepth() / 2.0F;

        if (!this.loggedOnce) {
            this.loggedOnce = true;
            Speleonautics.LOGGER.info(
                    "Rendering hologram structure: {} blocks, size {}x{}x{}, scale {}",
                    structure.blocks().size(),
                    structure.sizeX(),
                    structure.sizeY(),
                    structure.sizeZ(),
                    scale);
        }

        poseStack.pushPose();

        // Alex's Caves renders holograms through the entity-model path, which wraps the call in
        // scale(-1, -1, 1) because entity models are y-down. Block models are y-up, so applying the
        // same flip once more cancels it out (S * S = identity) and restores a normal y-up space.
        poseStack.scale(-1.0F, -1.0F, 1.0F);

        for (int i = 0; i < structure.blocks().size(); i++) {
            final BlockState state = structure.palette().get(i);
            if (state.isAir()) {
                continue;
            }

            final BlockPos pos = structure.blocks().get(i);
            poseStack.pushPose();
            poseStack.translate(
                    offsetX + pos.getX() * scale,
                    pos.getY() * scale,
                    offsetZ + pos.getZ() * scale);
            poseStack.scale(scale, scale, scale);

            // Static block geometry. Blocks whose visuals come from a block entity renderer declare
            // ENTITYBLOCK_ANIMATED and have no baked geometry at all.
            if (state.getRenderShape() != RenderShape.ENTITYBLOCK_ANIMATED) {
                dispatcher.renderBatched(
                        state,
                        BlockPos.ZERO,
                        entity.level(),
                        poseStack,
                        consumer,
                        false,
                        this.random);
            }

            // A block entity renderer draws what a block model cannot: chests, signs, and aeronautics'
            // wheel mount, whose tire lives in the block entity and never appears in the block model.
            if (state.hasBlockEntity()) {
                this.renderBlockEntity(state, structure, i, entity.level(), poseStack, packedLight, packedOverlay);
            }

            poseStack.popPose();
        }

        poseStack.popPose();
    }

    /**
     * Blocks refuse to give up their visual state to a block model (chests, signs, aeronautics' tires),
     * so instantiate a throwaway block entity, restore its saved data, and run its real renderer.
     * {@link HologramRenderTypes} sends its output into the projector's hologram framebuffer, so it picks
     * up the same colour and VHS post effect as the block geometry.
     */
    private void renderBlockEntity(
            BlockState state,
            HologramStructure structure,
            int index,
            Level level,
            PoseStack poseStack,
            int packedLight,
            int packedOverlay) {
        if (!(state.getBlock() instanceof EntityBlock entityBlock)) {
            return;
        }

        final BlockEntity blockEntity = entityBlock.newBlockEntity(BlockPos.ZERO, state);
        if (blockEntity == null) {
            return;
        }

        try {
            blockEntity.setLevel(level);

            final CompoundTag saved = structure.blockEntityData(index);
            if (saved != null) {
                blockEntity.loadWithComponents(saved.copy(), level.registryAccess());
            }

            final BlockEntityRenderer<BlockEntity> renderer =
                    Minecraft.getInstance().getBlockEntityRenderDispatcher().getRenderer(blockEntity);

            if (renderer == null) {
                return;
            }

            renderer.render(
                    blockEntity,
                    0.0F,
                    poseStack,
                    HologramRenderTypes.bufferSource(),
                    packedLight,
                    packedOverlay);
        } catch (Exception exception) {
            if (!this.loggedFailure) {
                this.loggedFailure = true;
                Speleonautics.LOGGER.warn(
                        "Could not render a block entity hologram for {}",
                        state.getBlock(),
                        exception);
            }
        } finally {
            blockEntity.setLevel(null);
        }
    }
}
