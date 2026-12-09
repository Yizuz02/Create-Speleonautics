package com.speleonautics.compat.subterranodon;

import com.speleonautics.Speleonautics;
import com.speleonautics.items.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.items.ItemHandlerHelper;

final class ThrusterHarnessInteraction {
    private static final ResourceLocation WRENCH = ResourceLocation.fromNamespaceAndPath("create", "wrench");

    private ThrusterHarnessInteraction() {
    }

    static boolean handle(PlayerInteractEvent.EntityInteract event, TamableAnimal bird) {
        var player = event.getEntity();
        ItemStack held = event.getItemStack();
        ItemStack equipped = ThrusterFlight.harness(bird);
        if (held.is(ModItems.THRUSTER_HARNESS.get()) && equipped.isEmpty()) {
            if (player instanceof ServerPlayer) {
                ThrusterFlight.setHarness(bird, held);
                held.consume(1, player);
                bird.level().playSound(null, bird.blockPosition(), SoundEvents.LLAMA_SWAG.value(), SoundSource.NEUTRAL, 0.8F, 1.0F);
                Speleonautics.LOGGER.info("[Subterranodon] Equipped thruster harness on {}", bird.getUUID());
            }
            return true;
        }
        if (equipped.isEmpty()) {
            return false;
        }
        if (player.isShiftKeyDown() && WRENCH.equals(BuiltInRegistries.ITEM.getKey(held.getItem()))) {
            if (player instanceof ServerPlayer) {
                ThrusterFlight.setHarness(bird, ItemStack.EMPTY);
                ItemHandlerHelper.giveItemToPlayer(player, equipped.copy());
            }
            return true;
        }
        return false;
    }
}
