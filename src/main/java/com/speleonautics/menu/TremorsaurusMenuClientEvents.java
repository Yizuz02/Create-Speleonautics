package com.speleonautics.menu;

import com.speleonautics.Speleonautics;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = Speleonautics.MOD_ID, value = Dist.CLIENT)
public final class TremorsaurusMenuClientEvents {
    private TremorsaurusMenuClientEvents() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null
                && minecraft.screen == null
                && minecraft.player.getVehicle() != null
                && HarnessIdentity.isTremorsaurus(minecraft.player.getVehicle())
                && minecraft.options.keyInventory.consumeClick()) {
            PacketDistributor.sendToServer(new OpenTremorsaurusMenuPayload());
        }
    }

}
