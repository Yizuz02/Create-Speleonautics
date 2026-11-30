package com.speleonautics.menu;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.entity.player.Inventory;

public class TremorsaurusScreen extends AbstractContainerScreen<TremorsaurusMenu> {
    private static final ResourceLocation HORSE_INVENTORY =
            ResourceLocation.withDefaultNamespace("textures/gui/container/horse.png");
    private float mouseX;
    private float mouseY;

    public TremorsaurusScreen(TremorsaurusMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.inventoryLabelY = 72;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int left = (this.width - this.imageWidth) / 2;
        int top = (this.height - this.imageHeight) / 2;
        graphics.blit(HORSE_INVENTORY, left, top, 0, 0, this.imageWidth, this.imageHeight);
        graphics.blitSprite(ResourceLocation.withDefaultNamespace("container/horse/saddle_slot"),
                left + 7, top + 17, 18, 18);
        LivingEntity dinosaur = this.menu.dinosaur();
        if (dinosaur != null) {
            InventoryScreen.renderEntityInInventoryFollowsMouse(
                    graphics, left + 26, top + 18, left + 78, top + 70, 17, 0.25F,
                    this.mouseX, this.mouseY, dinosaur);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
    }
}
