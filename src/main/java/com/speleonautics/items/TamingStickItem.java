package com.speleonautics.items;

import com.speleonautics.Speleonautics;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class TamingStickItem extends Item {
    public TamingStickItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult interactLivingEntity(
            ItemStack stack,
            Player player,
            LivingEntity target,
            InteractionHand hand) {
        if (!(target instanceof TamableAnimal tamable)) {
            return InteractionResult.PASS;
        }

        if (player.level().isClientSide) {
            return InteractionResult.SUCCESS;
        }

        tamable.setOwnerUUID(player.getUUID());
        tamable.setTame(true, true);
        tamable.setPersistenceRequired();
        if (tamable.isBaby()) {
            tamable.setBaby(false);
        }

        player.displayClientMessage(
                Component.translatable("speleonautics.debug.taming_stick.tamed", target.getDisplayName())
                        .withStyle(ChatFormatting.GREEN), true);
        Speleonautics.LOGGER.debug(
                "Debug taming stick tamed {} ({}) for {}",
                target.getType().builtInRegistryHolder().key().location(),
                target.getUUID(),
                player.getGameProfile().getName());

        return InteractionResult.SUCCESS;
    }
}
