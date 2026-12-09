package com.speleonautics.menu;

import com.speleonautics.items.PrimordialFilter;
import com.speleonautics.items.PrimordialFilter.Mode;
import com.speleonautics.items.PrimordialFilter.Trait;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class PrimordialFilterMenu extends AbstractContainerMenu {
    public static final int INVENTORY_X = 15;
    public static final int INVENTORY_Y = 138;
    public static final int HOTBAR_Y = INVENTORY_Y + 58;
    public static final int TOGGLE_TRAIT = 10;
    public static final int TOGGLE_ANY = 20;
    public static final int CLEAR_TRAITS = 21;
    private final Inventory inventory;
    private final int inventorySlot;
    private final int sourceSlot;
    private final ItemStack original;
    private final DataSlot mode = DataSlot.standalone();
    private final DataSlot selected = DataSlot.standalone();
    private final DataSlot any = DataSlot.standalone();
    private final CompoundTag initialSample;

    public PrimordialFilterMenu(int id, Inventory inventory, RegistryFriendlyByteBuf data) {
        this(id, inventory, data.readVarInt());
    }

    public PrimordialFilterMenu(int id, Inventory inventory, int slot) {
        super(ModMenus.PRIMORDIAL_FILTER.get(), id);
        this.inventory = inventory;
        this.inventorySlot = slot;
        this.original = inventory.getItem(slot);
        this.initialSample = PrimordialFilter.read(this.original);
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addInventorySlot(9 + row * 9 + column, INVENTORY_X + column * 18, INVENTORY_Y + row * 18);
            }
        }
        for (int column = 0; column < 9; column++) {
            addInventorySlot(column, INVENTORY_X + column * 18, HOTBAR_Y);
        }
        if (slot >= 36) {
            this.sourceSlot = this.slots.size();
            addInventorySlot(slot, -100, -100);
        } else {
            this.sourceSlot = slot < 9 ? 27 + slot : slot - 9;
        }
        addDataSlot(this.mode);
        addDataSlot(this.selected);
        addDataSlot(this.any);
        update(this.initialSample);
    }

    private void addInventorySlot(int slot, int x, int y) {
        addSlot(new Slot(this.inventory, slot, x, y) {
            @Override
            public boolean mayPickup(Player player) {
                return slot != PrimordialFilterMenu.this.inventorySlot;
            }

            @Override
            public boolean mayPlace(ItemStack stack) {
                return slot != PrimordialFilterMenu.this.inventorySlot;
            }
        });
    }

    @Override
    public void clicked(int slot, int button, ClickType clickType, Player player) {
        if (clickType != ClickType.SWAP || button != this.inventorySlot) {
            super.clicked(slot, button, clickType, player);
        }
    }

    public Mode mode() {
        return Mode.values()[this.mode.get()];
    }

    public CompoundTag sample() {
        CompoundTag synchronizedData = PrimordialFilter.read(getSlot(this.sourceSlot).getItem());
        if (synchronizedData.isEmpty() && mode() == PrimordialFilter.mode(this.initialSample)) {
            synchronizedData = this.initialSample.copy();
        }
        if (PrimordialFilter.mode(synchronizedData) != mode()) {
            return PrimordialFilter.blank(mode());
        }
        synchronizedData.putInt("selected", this.selected.get());
        synchronizedData.putBoolean("any", this.any.get() != 0);
        return synchronizedData;
    }

    private void update(CompoundTag data) {
        this.mode.set(PrimordialFilter.mode(data).ordinal());
        this.selected.set(data.getInt("selected"));
        this.any.set(data.getBoolean("any") ? 1 : 0);
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (!stillValid(player)) {
            return false;
        }
        CompoundTag data = PrimordialFilter.read(this.original);
        if (button >= 0 && button < Mode.values().length) {
            Mode choice = Mode.values()[button];
            if (choice != PrimordialFilter.mode(data)) {
                data = PrimordialFilter.blank(choice);
            }
        } else if (PrimordialFilter.mode(data) == Mode.ENTITY && button == CLEAR_TRAITS) {
            data.putInt("selected", 0);
        } else if (PrimordialFilter.mode(data) == Mode.ENTITY && button == TOGGLE_ANY) {
            data.putBoolean("any", !data.getBoolean("any"));
        } else if (PrimordialFilter.mode(data) == Mode.ENTITY && button >= TOGGLE_TRAIT
                && button < TOGGLE_TRAIT + Trait.values().length) {
            int bit = Trait.values()[button - TOGGLE_TRAIT].bit();
            if ((data.getInt("traits") & bit) == 0) {
                return false;
            }
            data.putInt("selected", data.getInt("selected") ^ bit);
        } else {
            return false;
        }
        PrimordialFilter.write(this.original, data);
        this.inventory.setChanged();
        update(data);
        broadcastChanges();
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = getSlot(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved = index < 27 ? moveItemStackTo(stack, 27, 36, false) : moveItemStackTo(stack, 0, 27, false);
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.inventory.getItem(this.inventorySlot) == this.original
                && this.original.getItem() instanceof PrimordialFilter;
    }
}
