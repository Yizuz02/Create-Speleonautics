package com.speleonautics.incubator.client;

import com.simibubi.create.foundation.block.connected.AllCTTypes;
import com.simibubi.create.foundation.block.connected.CTModel;
import com.simibubi.create.foundation.block.connected.CTSpriteShiftEntry;
import com.simibubi.create.foundation.block.connected.CTSpriteShifter;
import com.simibubi.create.foundation.block.connected.CTType;
import com.simibubi.create.foundation.block.connected.ConnectedTextureBehaviour;
import com.speleonautics.Speleonautics;
import com.speleonautics.incubator.IncubatorContent;
import com.speleonautics.incubator.IncubatorDoorBlockEntity;
import com.speleonautics.incubator.IncubatorPanelBlock;
import java.util.List;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.registries.RegisterEvent;
import org.jetbrains.annotations.Nullable;

@EventBusSubscriber(modid = Speleonautics.MOD_ID, value = Dist.CLIENT)
public final class IncubatorPanelModels {
    private static ConnectedTextureBehaviour seams;

    @SubscribeEvent
    public static void registerShifts(RegisterEvent event) {
        if (event.getRegistryKey().equals(Registries.BLOCK)) seams = new PanelConnections();
    }

    @SubscribeEvent
    public static void wrapModels(ModelEvent.ModifyBakingResult event) {
        event.getModels().replaceAll((key, model) -> {
            if (!key.id().equals(IncubatorContent.PANEL.getId()) || "inventory".equals(key.variant())) return model;
            return key.variant().contains("access_panel=true") ? new DoorFallback(model) : new CTModel(model, seams);
        });
    }

    private static final class PanelConnections extends ConnectedTextureBehaviour {
        private final CTSpriteShiftEntry frame = shift("insulated_glass_panel_frame");
        private final CTSpriteShiftEntry glass = shift("insulated_glass_panel_glass");

        @Override
        public CTSpriteShiftEntry getShift(BlockState state, Direction face, @Nullable TextureAtlasSprite sprite) {
            if (sprite == null) return null;
            if (sprite == frame.getOriginal()) return frame;
            return sprite == glass.getOriginal() ? glass : null;
        }

        @Override
        public CTType getDataType(BlockAndTintGetter level, BlockPos pos, BlockState state, Direction face) {
            return face.getAxis() == state.getValue(BlockStateProperties.FACING).getAxis() ? AllCTTypes.OMNIDIRECTIONAL : null;
        }

        @Override
        public boolean buildContextForOccludedDirections() {
            return true;
        }

        @Override
        public boolean connectsTo(BlockState state, BlockState adjacent, BlockAndTintGetter level,
                BlockPos pos, BlockPos otherPos, Direction face) {
            return IncubatorPanelBlock.connects(state, adjacent);
        }

        private static CTSpriteShiftEntry shift(String name) {
            return CTSpriteShifter.getCT(AllCTTypes.OMNIDIRECTIONAL,
                    IncubatorContent.id("block/" + name), IncubatorContent.id("block/" + name + "_connected"));
        }
    }

    private static final class DoorFallback extends BakedModelWrapper<BakedModel> {
        private static final ModelProperty<Boolean> ANIMATED = new ModelProperty<>();

        DoorFallback(BakedModel original) {
            super(original);
        }

        @Override
        public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
            ModelData original = super.getModelData(level, pos, state, data);
            return level.getBlockEntity(pos) instanceof IncubatorDoorBlockEntity door
                    && door.getLevel() != null && !door.isRemoved()
                    ? original.derive().with(ANIMATED, true).build() : original;
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random,
                ModelData data, @Nullable RenderType type) {
            return data.has(ANIMATED) ? List.of() : super.getQuads(state, side, random, data, type);
        }
    }

    private IncubatorPanelModels() {
    }
}
