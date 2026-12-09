package com.speleonautics.blocks;

import com.simibubi.create.foundation.block.connected.AllCTTypes;
import com.simibubi.create.foundation.block.connected.CTModel;
import com.simibubi.create.foundation.block.connected.CTSpriteShiftEntry;
import com.simibubi.create.foundation.block.connected.CTSpriteShifter;
import com.simibubi.create.foundation.block.connected.ConnectedTextureBehaviour;
import com.speleonautics.Speleonautics;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import org.jetbrains.annotations.Nullable;

@EventBusSubscriber(modid = Speleonautics.MOD_ID, value = Dist.CLIENT)
public final class HarnessPanelModels {
    private static ConnectedTextureBehaviour connections;

    private HarnessPanelModels() {
    }

    @SubscribeEvent
    public static void registerShifts(RegisterEvent event) {
        if (event.getRegistryKey().equals(Registries.BLOCK)) {
            connections = new PanelConnections();
        }
    }

    @SubscribeEvent
    public static void wrapModels(ModelEvent.ModifyBakingResult event) {
        event.getModels().replaceAll((key, model) ->
                key.id().equals(ModBlocks.HARNESS_PANEL.getId()) && key.variant().isEmpty()
                        ? new CTModel(model, connections) : model);
    }

    private static final class PanelConnections extends ConnectedTextureBehaviour.Base {
        private final CTSpriteShiftEntry surface = CTSpriteShifter.getCT(AllCTTypes.OMNIDIRECTIONAL,
                ResourceLocation.fromNamespaceAndPath(Speleonautics.MOD_ID, "block/harness_panel_surface"),
                ResourceLocation.fromNamespaceAndPath(Speleonautics.MOD_ID, "block/harness_panel_surface_connected"));

        @Override
        public @Nullable CTSpriteShiftEntry getShift(BlockState state, Direction face, @Nullable TextureAtlasSprite sprite) {
            return face.getAxis() == Direction.Axis.Y ? surface : null;
        }
    }
}
