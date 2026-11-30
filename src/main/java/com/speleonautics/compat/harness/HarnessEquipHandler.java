package com.speleonautics.compat.harness;

import com.speleonautics.Speleonautics;
import com.speleonautics.entities.HarnessEquipmentAccess;
import com.speleonautics.items.ModItems;
import net.minecraft.server.level.ServerLevel;
import com.speleonautics.menu.HarnessIdentity;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = Speleonautics.MOD_ID)
public final class HarnessEquipHandler {
    private HarnessEquipHandler() {
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        Player player = event.getEntity();
        if (!(event.getTarget() instanceof LivingEntity dinosaur)
                || !isHarnessable(dinosaur)
                || player.getItemInHand(event.getHand()).isEmpty()
                || !player.getItemInHand(event.getHand()).is(ModItems.TREMORSAURUS_HARNESS.get())
                || !HarnessEquipmentAccess.get(dinosaur).isEmpty()) {
            return;
        }

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!player.level().isClientSide) {
            ItemStack held = player.getItemInHand(event.getHand());
            ItemStack harness = new ItemStack(ModItems.TREMORSAURUS_HARNESS.get());
            HarnessEquipmentAccess.set(dinosaur, harness);
            if (dinosaur.level() instanceof ServerLevel serverLevel && !HarnessSubLevelManager.create(serverLevel, dinosaur)) {
                HarnessEquipmentAccess.set(dinosaur, ItemStack.EMPTY);
                return;
            }
            if (!player.hasInfiniteMaterials()) {
                held.shrink(1);
            }
            dinosaur.level().playSound(
                    null, dinosaur.blockPosition(), SoundEvents.LLAMA_SWAG.value(), SoundSource.NEUTRAL, 1.0F, 1.0F);
        }
    }

    @SubscribeEvent
    public static void onLivingDrops(LivingDropsEvent event) {
        LivingEntity dinosaur = event.getEntity();
        if (!isTremorsaurus(dinosaur)) {
            return;
        }

        if (dinosaur.level() instanceof ServerLevel serverLevel) {
            HarnessSubLevelManager.release(serverLevel, dinosaur, "carrier died");
        }
        ItemStack harness = HarnessEquipmentAccess.get(dinosaur);
        if (harness.isEmpty()) {
            return;
        }

        if (!dinosaur.level().isClientSide) {
            event.getDrops().add(new net.minecraft.world.entity.item.ItemEntity(
                    dinosaur.level(), dinosaur.getX(), dinosaur.getY(), dinosaur.getZ(), harness.copy()));
            HarnessEquipmentAccess.set(dinosaur, ItemStack.EMPTY);
        }
    }

    public static boolean isHarnessable(Entity entity) {
        return isTremorsaurus(entity)
                && entity instanceof TamableAnimal tamable
                && tamable.isTame()
                && !tamable.isBaby();
    }

    public static boolean isTremorsaurus(Entity entity) {
        return entity.getType().builtInRegistryHolder().key().location().equals(HarnessIdentity.TREMORSAURUS);
    }

    public static boolean isEquipped(Entity entity) {
        return !HarnessEquipmentAccess.get(entity).isEmpty();
    }
}
