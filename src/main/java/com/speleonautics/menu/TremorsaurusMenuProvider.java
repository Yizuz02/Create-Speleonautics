package com.speleonautics.menu;

import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;

public record TremorsaurusMenuProvider(LivingEntity dinosaur) implements MenuProvider {
    @Override
    public Component getDisplayName() {
        return this.dinosaur.getDisplayName();
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new TremorsaurusMenu(containerId, inventory, this.dinosaur);
    }

}
