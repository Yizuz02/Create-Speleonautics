package com.speleonautics.menu;

import com.speleonautics.Speleonautics;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = Speleonautics.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class TremorsaurusScreenEvents {
    private TremorsaurusScreenEvents() {
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.TREMORSAURUS_EQUIPMENT.get(), TremorsaurusScreen::new);
        event.register(ModMenus.SUBTERRANODON_BARREL.get(), SubterranodonBarrelScreen::new);
        event.register(ModMenus.PRIMORDIAL_FILTER.get(), PrimordialFilterScreen::new);
    }
}
