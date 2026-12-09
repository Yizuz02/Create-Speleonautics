package com.speleonautics.menu;

import com.speleonautics.compat.subterranodon.SubterranodonCargo;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class SubterranodonBarrelScreen extends AbstractContainerScreen<SubterranodonBarrelMenu> {
    private Button dropMode;
    private Button dispatch;

    public SubterranodonBarrelScreen(SubterranodonBarrelMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageHeight = 158;
        this.inventoryLabelY = 64;
    }

    @Override
    protected void init() {
        super.init();
        this.dropMode = addRenderableWidget(Button.builder(Component.empty(),
                button -> this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, SubterranodonBarrelMenu.CYCLE_MODE))
                .bounds(this.leftPos + 8, this.topPos + 43, 88, 17).build());
        this.dispatch = addRenderableWidget(Button.builder(Component.translatable("gui.speleonautics.subterranodon.dispatch"),
                button -> this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, SubterranodonBarrelMenu.DISPATCH))
                .bounds(this.leftPos + 103, this.topPos + 43, 65, 17).build());
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.fill(this.leftPos, this.topPos, this.leftPos + this.imageWidth,
                this.topPos + this.imageHeight, 0xff373737);
        graphics.fill(this.leftPos + 2, this.topPos + 2, this.leftPos + this.imageWidth - 2,
                this.topPos + this.imageHeight - 2, 0xffc6c6c6);
        for (var slot : this.menu.slots) {
            int x = this.leftPos + slot.x;
            int y = this.topPos + slot.y;
            graphics.fill(x - 1, y - 1, x + 17, y + 17, 0xff373737);
            graphics.fill(x, y, x + 17, y + 17, 0xff8b8b8b);
        }
        if (!this.menu.getSlot(SubterranodonCargo.FILTER).hasItem()) {
            graphics.drawString(this.font, "◇", this.leftPos + 81, this.topPos + 26, 0xffe6d4a2, false);
        }
        var harnessSlot = this.menu.getSlot(SubterranodonBarrelMenu.HARNESS);
        if (!harnessSlot.hasItem()) {
            graphics.drawString(this.font, "◇", this.leftPos + harnessSlot.x + 5, this.topPos + harnessSlot.y + 4,
                    0xffe6d4a2, false);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.dispatch.active = this.menu.canDispatch();
        this.dropMode.setMessage(Component.translatable(this.menu.repeats()
                ? "gui.speleonautics.subterranodon.repeat_drops" : "gui.speleonautics.subterranodon.single_drop"));
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        var filterSlot = this.menu.getSlot(SubterranodonCargo.FILTER);
        if (!filterSlot.hasItem() && isHovering(filterSlot.x, filterSlot.y, 16, 16, mouseX, mouseY)) {
            graphics.renderTooltip(this.font, Component.translatable("item.speleonautics.primordial_filter"), mouseX, mouseY);
        }
        var harnessSlot = this.menu.getSlot(SubterranodonBarrelMenu.HARNESS);
        if (!harnessSlot.hasItem() && isHovering(harnessSlot.x, harnessSlot.y, 16, 16, mouseX, mouseY)) {
            graphics.renderTooltip(this.font, Component.translatable("block.speleonautics.thruster_harness"), mouseX, mouseY);
        }
    }
}
