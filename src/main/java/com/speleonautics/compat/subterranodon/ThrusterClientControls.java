package com.speleonautics.compat.subterranodon;

import com.speleonautics.Speleonautics;
import com.speleonautics.items.ThrusterHarnessItem;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = Speleonautics.MOD_ID, value = Dist.CLIENT)
public final class ThrusterClientControls {
    static final KeyMapping BOOST = new KeyMapping("key.speleonautics.thruster_boost", GLFW.GLFW_KEY_R, "key.categories.speleonautics");
    private static final ResourceLocation TANK =
            ResourceLocation.fromNamespaceAndPath(Speleonautics.MOD_ID, "textures/gui/thruster_fuel.png");
    private static ThrusterInputPayload lastInput;

    private ThrusterClientControls() {
    }

    @SubscribeEvent
    public static void updateInput(ClientTickEvent.Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        var rider = minecraft.player;
        var bird = rider == null ? null : ThrusterFlight.equippedMount(rider);
        if (bird == null) {
            lastInput = null;
            return;
        }
        boolean canControl = minecraft.screen == null && !minecraft.isPaused();
        boolean ascend = canControl && minecraft.options.keyJump.isDown() && !minecraft.options.keySprint.isDown();
        boolean boost = canControl && BOOST.isDown() && minecraft.options.keyUp.isDown();
        ThrusterFlight.setControls(bird, rider, ascend, boost);
        var input = new ThrusterInputPayload(bird.getId(), ascend, boost);
        if (!input.equals(lastInput) || ((ascend || boost) && rider.tickCount % 4 == 0)) {
            PacketDistributor.sendToServer(input);
            lastInput = input;
        }
    }

    @SubscribeEvent
    public static void drawFuelGauge(RenderGuiLayerEvent.Post event) {
        if (!VanillaGuiLayers.HOTBAR.equals(event.getName())) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        var rider = minecraft.player;
        var bird = rider == null ? null : ThrusterFlight.equippedMount(rider);
        if (bird == null || minecraft.options.hideGui) {
            return;
        }
        var graphics = event.getGuiGraphics();
        int rows = Math.max(minecraft.gui.leftHeight, minecraft.gui.rightHeight) + (rider.getArmorValue() > 0 ? 25 : 0);
        int x = graphics.guiWidth() / 2 - 22;
        int y = graphics.guiHeight() - Math.max(53, rows) - 19;
        graphics.blit(TANK, x, y, 0, 0, 43, 12, 43, 24);
        int fuel = ThrusterHarnessItem.fuel(ThrusterFlight.harness(bird)).getAmount();
        int fill = Math.clamp((int) Math.ceil(fuel * 31.0 / ThrusterHarnessItem.CAPACITY), 0, 31);
        if (fill > 0) {
            graphics.blit(TANK, x + 6, y + 3, 6, 15, fill, 6, 43, 24);
        }
    }
}
