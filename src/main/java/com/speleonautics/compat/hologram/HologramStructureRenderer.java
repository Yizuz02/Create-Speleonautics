package com.speleonautics.compat.hologram;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;

/**
 * Renders a captured sub-level structure. The texture is the block atlas because the model samples
 * block sprites directly.
 */
public class HologramStructureRenderer
        extends LivingEntityRenderer<HologramStructureEntity, HologramStructureModel> {

    public HologramStructureRenderer(EntityRendererProvider.Context context) {
        super(context, new HologramStructureModel(), 0.0F);
    }

    @Override
    public ResourceLocation getTextureLocation(HologramStructureEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
