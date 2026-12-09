package com.speleonautics.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.speleonautics.Speleonautics;
import com.speleonautics.blocks.Cave;
import com.speleonautics.blocks.ModBlocks;
import com.speleonautics.items.ModCreativeTabs;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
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
    @Unique private static final int SPELEONAUTICS_VISIBLE_ROWS = 5;
    @Unique private static final int SPELEONAUTICS_ROW_HEIGHT = 18;
    @Unique private final Map<Cave, Integer> speleonautics$headerRows = new EnumMap<>(Cave.class);
    @Unique private final Map<Cave, Boolean> speleonautics$emptySections = new EnumMap<>(Cave.class);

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

        Map<Item, Cave> stoneCaves = new IdentityHashMap<>();
        Map<Cave, List<ItemStack>> sections = new EnumMap<>(Cave.class);
        for (Cave cave : Cave.values()) {
            sections.put(cave, new ArrayList<>());
            for (var block : ModBlocks.caveStoneBlocks(cave)) {
                stoneCaves.put(block.get().asItem(), cave);
            }
        }
        for (ItemStack stack : items) {
            Cave cave = stoneCaves.getOrDefault(stack.getItem(), Cave.PRIMORDIAL_CAVES);
            sections.get(cave).add(stack);
        }

        this.speleonautics$headerRows.clear();
        this.speleonautics$emptySections.clear();
        List<ItemStack> grid = new ArrayList<>();
        for (Cave cave : Cave.values()) {
            List<ItemStack> caveItems = sections.get(cave);
            this.speleonautics$headerRows.put(cave, grid.size() / SPELEONAUTICS_COLUMNS);
            this.speleonautics$emptySections.put(cave, caveItems.isEmpty());
            grid.addAll(Collections.nCopies(SPELEONAUTICS_COLUMNS, ItemStack.EMPTY));
            grid.addAll(caveItems);
            int padding = Math.floorMod(-caveItems.size(), SPELEONAUTICS_COLUMNS);
            grid.addAll(Collections.nCopies(padding, ItemStack.EMPTY));
        }
        return grid;
    }

    @Inject(method = "renderBg", at = @At("TAIL"))
    private void speleonautics$drawCaveHeaders(GuiGraphics graphics, float partialTick, int mouseX, int mouseY,
            CallbackInfo callback) {
        if (selectedTab != ModCreativeTabs.SPELEONAUTICS.get()) {
            return;
        }
        int firstRow = speleonautics$firstRow();
        int x = this.leftPos + 8;
        int width = SPELEONAUTICS_COLUMNS * SPELEONAUTICS_ROW_HEIGHT;
        for (var header : this.speleonautics$headerRows.entrySet()) {
            int visibleRow = header.getValue() - firstRow;
            if (visibleRow < 0 || visibleRow >= SPELEONAUTICS_VISIBLE_ROWS) {
                continue;
            }
            Cave cave = header.getKey();
            int y = this.topPos + 17 + visibleRow * SPELEONAUTICS_ROW_HEIGHT;
            ResourceLocation sprite = ResourceLocation.fromNamespaceAndPath(Speleonautics.MOD_ID,
                    "creative_sections/" + cave.id());
            graphics.blitSprite(sprite, x, y, width, SPELEONAUTICS_ROW_HEIGHT);
            Component title = Component.translatable("biome.alexscaves." + cave.id());
            graphics.drawString(this.font, title, x + 6, y + 5, 0xfff7f2e4, true);
            if (this.speleonautics$emptySections.get(cave)) {
                Component empty = Component.translatable("gui.speleonautics.creative_section.empty");
                int emptyX = x + width - this.font.width(empty) - 6;
                if (emptyX > x + 12 + this.font.width(title)) {
                    graphics.drawString(this.font, empty, emptyX, y + 5, 0xffded3e0, true);
                }
            }
        }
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
                && slot.index >= 0 && slot.index < SPELEONAUTICS_COLUMNS * SPELEONAUTICS_VISIBLE_ROWS
                && this.speleonautics$headerRows.containsValue(speleonautics$firstRow() + slot.index / SPELEONAUTICS_COLUMNS);
    }

    @Unique
    private int speleonautics$firstRow() {
        return ((CreativeItemPickerMenuAccessor) this.menu).speleonautics$getRowIndexForScroll(this.scrollOffs);
    }
}
