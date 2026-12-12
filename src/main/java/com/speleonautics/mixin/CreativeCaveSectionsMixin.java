package com.speleonautics.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.speleonautics.Speleonautics;
import com.speleonautics.blocks.Cave;
import com.speleonautics.items.ModCreativeTabs;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CreativeModeInventoryScreen.class, remap = false)
public abstract class CreativeCaveSectionsMixin extends AbstractContainerScreen<CreativeModeInventoryScreen.ItemPickerMenu> {
    @Shadow private static CreativeModeTab selectedTab;
    @Shadow private float scrollOffs;

    @Unique private static final int SPELEONAUTICS_COLUMNS = 9;
    @Unique private static final int SPELEONAUTICS_ROW_HEIGHT = 18;

    protected CreativeCaveSectionsMixin(CreativeModeInventoryScreen.ItemPickerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @ModifyExpressionValue(method = "selectTab", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/CreativeModeTab;getDisplayItems()Ljava/util/Collection;"))
    private Collection<ItemStack> speleonautics$selectCaveSections(Collection<ItemStack> items) {
        return speleonautics$layout(items);
    }

    @ModifyVariable(method = "refreshCurrentTabContents", at = @At("HEAD"), argsOnly = true)
    private Collection<ItemStack> speleonautics$refreshCaveSections(Collection<ItemStack> items) {
        return speleonautics$layout(items);
    }

    @Unique
    private Collection<ItemStack> speleonautics$layout(Collection<ItemStack> items) {
        if (selectedTab != ModCreativeTabs.SPELEONAUTICS.get()) {
            return items;
        }

        List<ItemStack> grid = new ArrayList<>(SPELEONAUTICS_COLUMNS + items.size());
        grid.addAll(Collections.nCopies(SPELEONAUTICS_COLUMNS, ItemStack.EMPTY));
        grid.addAll(items);
        return grid;
    }

    @Inject(method = "renderBg", at = @At("TAIL"))
    private void speleonautics$drawCaveHeaders(GuiGraphics graphics, float partialTick, int mouseX, int mouseY,
            CallbackInfo callback) {
        if (selectedTab != ModCreativeTabs.SPELEONAUTICS.get() || speleonautics$firstRow() != 0) {
            return;
        }
        int x = this.leftPos + 8;
        int y = this.topPos + 17;
        int width = SPELEONAUTICS_COLUMNS * SPELEONAUTICS_ROW_HEIGHT;
        String caveId = Cave.PRIMORDIAL_CAVES.id();
        ResourceLocation sprite = ResourceLocation.fromNamespaceAndPath(Speleonautics.MOD_ID,
                "creative_sections/" + caveId);
        graphics.blitSprite(sprite, x, y, width, SPELEONAUTICS_ROW_HEIGHT);
        Component title = Component.translatable("biome.alexscaves." + caveId);
        graphics.drawString(this.font, title, x + 6, y + 5, 0xfff7f2e4, true);
    }

    @Inject(method = "slotClicked", at = @At("HEAD"), cancellable = true)
    private void speleonautics$ignoreHeaderClick(Slot slot, int slotId, int mouseButton, ClickType type, CallbackInfo callback) {
        if (slot != null && speleonautics$isHeaderSlot(slot)) {
            callback.cancel();
        }
    }

    @Override
    protected void renderSlotHighlight(GuiGraphics graphics, Slot slot, int mouseX, int mouseY, float partialTick) {
        if (!speleonautics$isHeaderSlot(slot)) {
            super.renderSlotHighlight(graphics, slot, mouseX, mouseY, partialTick);
        }
    }

    @Unique
    private boolean speleonautics$isHeaderSlot(Slot slot) {
        return selectedTab == ModCreativeTabs.SPELEONAUTICS.get()
                && slot.index >= 0 && slot.index < SPELEONAUTICS_COLUMNS
                && speleonautics$firstRow() == 0;
    }

    @Unique
    private int speleonautics$firstRow() {
        return ((CreativeItemPickerMenuAccessor) this.menu).speleonautics$getRowIndexForScroll(this.scrollOffs);
    }
}
