package com.speleonautics.menu;

import com.speleonautics.compat.harness.HarnessSubLevelManager;
import com.speleonautics.entities.HarnessEquipmentAccess;
import com.speleonautics.items.ModItems;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class TremorsaurusMenu extends AbstractContainerMenu {
    private final LivingEntity dinosaur;
    private final Container equipment;

    public TremorsaurusMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf data) {
        this(containerId, inventory, findDinosaur(inventory.player.level(), data.readVarInt()));
    }

    public TremorsaurusMenu(int containerId, Inventory inventory, LivingEntity dinosaur) {
        super(ModMenus.TREMORSAURUS_EQUIPMENT.get(), containerId);
        this.dinosaur = dinosaur;
        this.equipment = createEquipmentContainer(dinosaur);
        this.addSlot(new Slot(this.equipment, 0, 8, 18) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(ModItems.TREMORSAURUS_HARNESS.get()) && !this.hasItem();
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                this.addSlot(new Slot(inventory, column + row * 9 + 9, 8 + column * 18, 84 + row * 18));
            }
        }

        for (int column = 0; column < 9; column++) {
            this.addSlot(new Slot(inventory, column, 8 + column * 18, 142));
        }
    }

    private static LivingEntity findDinosaur(Level level, int entityId) {
        Entity entity = level.getEntity(entityId);
        if (entity instanceof LivingEntity living && HarnessIdentity.isTremorsaurus(living)) {
            return living;
        }
        throw new IllegalStateException("Tremorsaurus menu opened without its entity");
    }

    private static Container createEquipmentContainer(LivingEntity dinosaur) {
        SimpleContainer container = new SimpleContainer(HarnessEquipmentAccess.get(dinosaur));
        container.addListener(changed -> {
            ItemStack previous = HarnessEquipmentAccess.get(dinosaur);
            ItemStack current = changed.getItem(0);
            if (!previous.isEmpty() && current.isEmpty()
                    && dinosaur.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                HarnessSubLevelManager.release(serverLevel, dinosaur, "harness removed");
            }
            HarnessEquipmentAccess.setStackPreservingSubLevel(dinosaur, current);
        });
        return container;
    }

    public LivingEntity dinosaur() {
        return this.dinosaur;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.dinosaur != null
                && this.dinosaur.isAlive()
                && player.getVehicle() == this.dinosaur;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack moved = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            moved = stack.copy();
            if (index == 0) {
                if (!this.moveItemStackTo(stack, 1, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else if (this.getSlot(0).mayPlace(stack)) {
                if (!this.moveItemStackTo(stack, 0, 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (index < 28) {
                if (!this.moveItemStackTo(stack, 28, 37, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (!this.moveItemStackTo(stack, 1, 28, false)) {
                return ItemStack.EMPTY;
            }

            if (stack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
        }
        return moved;
    }
}
