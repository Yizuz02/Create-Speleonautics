package com.speleonautics.compat.subterranodon;

import com.mojang.blaze3d.platform.InputConstants;
import com.speleonautics.Speleonautics;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.TamableAnimal;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = Speleonautics.MOD_ID, value = Dist.CLIENT)
public final class SubterranodonDropControls {
    static final KeyMapping DROP_BOMB = new KeyMapping("key.speleonautics.subterranodon_drop_bomb",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, "key.categories.speleonautics");

    private SubterranodonDropControls() {
    }

    @SubscribeEvent
    public static void onKey(InputEvent.Key event) {
        if (event.getAction() == GLFW.GLFW_PRESS) {
            requestDrop(InputConstants.getKey(event.getKey(), event.getScanCode()));
        }
    }

    @SubscribeEvent
    public static void onMouseButton(InputEvent.MouseButton.Post event) {
        if (event.getAction() == GLFW.GLFW_PRESS) {
            requestDrop(InputConstants.Type.MOUSE.getOrCreate(event.getButton()));
        }
    }

    private static void requestDrop(InputConstants.Key key) {
        Minecraft minecraft = Minecraft.getInstance();
        var rider = minecraft.player;
        if (rider != null && minecraft.screen == null && !minecraft.isPaused()
                && DROP_BOMB.isActiveAndMatches(key) && rider.getVehicle() instanceof TamableAnimal bird
                && SubterranodonCargo.isSubterranodon(bird) && bird.getControllingPassenger() == rider) {
            PacketDistributor.sendToServer(new SubterranodonDropPayload(bird.getId()));
        }
    }
}
