package com.speleonautics.incubator.client;

import com.simibubi.create.content.decoration.encasing.EncasedCTBehaviour;
import com.simibubi.create.foundation.block.connected.AllCTTypes;
import com.simibubi.create.foundation.block.connected.CTSpriteShifter;
import com.simibubi.create.foundation.data.CreateRegistrate;
import com.speleonautics.Speleonautics;
import com.speleonautics.incubator.IncubatorContent;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(modid = Speleonautics.MOD_ID, value = Dist.CLIENT)
public final class IncubatorCasingTextures {
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void register(RegisterEvent event) {
        if (!event.getRegistryKey().equals(Registries.BLOCK)) return;
        Block casing = IncubatorContent.CASING.get();
        var shift = CTSpriteShifter.getCT(AllCTTypes.OMNIDIRECTIONAL, IncubatorContent.id("block/insulated_casing"),
                IncubatorContent.id("block/insulated_casing_connected"));
        CreateRegistrate.<Block>casingConnectivity((block, connectivity) -> connectivity.makeCasing(block, shift))
                .accept(casing);
        CreateRegistrate.connectedTextures(() -> new EncasedCTBehaviour(shift)).accept(casing);
    }

    private IncubatorCasingTextures() {
    }
}
