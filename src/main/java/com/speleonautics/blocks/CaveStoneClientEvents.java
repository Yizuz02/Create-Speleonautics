package com.speleonautics.blocks;

import com.simibubi.create.foundation.block.connected.AllCTTypes;
import com.simibubi.create.foundation.block.connected.CTSpriteShiftEntry;
import com.simibubi.create.foundation.block.connected.CTSpriteShifter;
import com.simibubi.create.foundation.block.connected.HorizontalCTBehaviour;
import com.simibubi.create.foundation.block.connected.RotatedPillarCTBehaviour;
import com.simibubi.create.foundation.data.CreateRegistrate;
import com.speleonautics.Speleonautics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

@EventBusSubscriber(modid = Speleonautics.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class CaveStoneClientEvents {
    private CaveStoneClientEvents() {
    }

    @SubscribeEvent
    public static void registerConnectedTextures(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            for (var family : ModBlocks.CAVE_STONE_FAMILIES) {
                var cap = stoneShift(family, AllCTTypes.OMNIDIRECTIONAL, "cap");
                CreateRegistrate.connectedTextures(() -> new HorizontalCTBehaviour(
                        stoneShift(family, AllCTTypes.HORIZONTAL_KRYPPERS, "layered"), cap))
                        .accept(family.layered().get());
                CreateRegistrate.connectedTextures(() -> new RotatedPillarCTBehaviour(
                        stoneShift(family, AllCTTypes.RECTANGLE, "pillar"), cap))
                        .accept(family.pillar().get());
            }
        });
    }

    private static CTSpriteShiftEntry stoneShift(ModBlocks.StoneFamily family, AllCTTypes type, String pattern) {
        String path = "block/palettes/stone_types/" + pattern + "/" + family.template() + "_cut_" + pattern;
        String suffix = "_speleonautics_" + family.name();
        return CTSpriteShifter.getCT(type, ResourceLocation.fromNamespaceAndPath("create", path + suffix),
                ResourceLocation.fromNamespaceAndPath("create", path + "_connected" + suffix));
    }
}
