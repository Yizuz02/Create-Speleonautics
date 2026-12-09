package com.speleonautics.menu;

import com.speleonautics.compat.subterranodon.SubterranodonCargo;
import com.speleonautics.compat.subterranodon.SubterranodonEvents;
import com.speleonautics.compat.subterranodon.ThrusterFlight;
import com.speleonautics.items.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.ticks.ContainerSingleItem;
import org.jetbrains.annotations.Nullable;

public final class SubterranodonBarrelMenu extends AbstractContainerMenu {
    public static final int CYCLE_MODE = 0;
    public static final int DISPATCH = 1;
    public static final int HARNESS = SubterranodonCargo.SIZE;
    private static final int FIRST_PLAYER_SLOT = HARNESS + 1;
    private final @Nullable TamableAnimal bird;
    private final SubterranodonCargo cargo;
    private final DataSlot repeat = DataSlot.standalone();

    public SubterranodonBarrelMenu(int id, Inventory inventory) {
        this(id, inventory, null);
    }

    public SubterranodonBarrelMenu(int id, Inventory inventory, @Nullable TamableAnimal bird) {
        super(ModMenus.SUBTERRANODON_BARREL.get(), id);
        this.bird = bird;
        this.cargo = bird == null ? new SubterranodonCargo() : SubterranodonCargo.of(bird);
        this.repeat.set(this.cargo.repeats() ? 1 : 0);
        addDataSlot(this.repeat);

        addCargoSlot(SubterranodonCargo.GOGGLES, 8, 22);
        addCargoSlot(SubterranodonCargo.BARREL, 26, 22);
        for (int slot = 0; slot < 3; slot++) {
            addCargoSlot(SubterranodonCargo.FIRST_PAYLOAD + slot, 114 + slot * 18, 22);
        }
        addCargoSlot(SubterranodonCargo.FILTER, 76, 22);
        addSlot(new Slot(bird == null ? new SimpleContainer(1) : new HarnessContainer(bird), 0, 44, 22) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(ModItems.THRUSTER_HARNESS.get());
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, 9 + row * 9 + column, 8 + column * 18, 76 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, 134));
        }
    }

    private void addCargoSlot(int slot, int x, int y) {
        addSlot(new Slot(this.cargo, slot, x, y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return SubterranodonCargo.accepts(slot, stack) && (!SubterranodonCargo.isPayload(slot)
                        || SubterranodonBarrelMenu.this.getSlot(SubterranodonCargo.BARREL).hasItem());
            }

            @Override
            public boolean mayPickup(Player player) {
                return slot != SubterranodonCargo.BARREL || SubterranodonBarrelMenu.this.cargo.payloadSlot() < 0;
            }

            @Override
            public int getMaxStackSize() {
                return SubterranodonCargo.slotLimit(slot);
            }
        });
    }

    public boolean repeats() {
        return this.repeat.get() != 0;
    }

    public boolean canDispatch() {
        return this.cargo.ready();
    }

    @Override
    public void broadcastChanges() {
        if (this.bird != null) {
            this.repeat.set(this.cargo.repeats() ? 1 : 0);
        }
        super.broadcastChanges();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (this.bird == null || !(player instanceof ServerPlayer owner) || !stillValid(player)) {
            return false;
        }
        if (id == CYCLE_MODE) {
            this.cargo.setRepeats(!this.cargo.repeats());
            broadcastChanges();
            return true;
        }
        if (id == DISPATCH && SubterranodonEvents.dispatch(owner, this.bird)) {
            owner.closeContainer();
            return true;
        }
        return false;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.bird == null || canAccess(this.bird, player);
    }

    private static boolean canAccess(TamableAnimal bird, Player player) {
        return bird.isAlive() && bird.isOwnedBy(player) && bird.distanceToSqr(player) <= 64;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = getSlot(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index == HARNESS) {
            // Move a detached stack so the equipment changes only after the transfer succeeds.
            stack = stack.copy();
        }
        if (index < FIRST_PLAYER_SLOT) {
            if (!moveItemStackTo(stack, FIRST_PLAYER_SLOT, this.slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, 0, FIRST_PLAYER_SLOT, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return original;
    }

    private record HarnessContainer(TamableAnimal bird) implements ContainerSingleItem {
        @Override
        public ItemStack getTheItem() {
            return ThrusterFlight.harness(this.bird);
        }

        @Override
        public void setTheItem(ItemStack stack) {
            ThrusterFlight.setHarness(this.bird, stack);
        }

        @Override
        public ItemStack splitTheItem(int amount) {
            if (amount <= 0) {
                return ItemStack.EMPTY;
            }
            ItemStack stack = getTheItem().copy();
            setTheItem(ItemStack.EMPTY);
            return stack;
        }

        @Override
        public void setChanged() {
            // Replacing the attachment synchronizes the equipment change.
        }

        @Override
        public boolean stillValid(Player player) {
            return canAccess(this.bird, player);
        }
    }
}
