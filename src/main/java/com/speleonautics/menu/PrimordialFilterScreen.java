package com.speleonautics.menu;

import com.simibubi.create.foundation.gui.AllIcons;
import com.speleonautics.items.ModItems;
import com.speleonautics.items.PrimordialFilter;
import com.speleonautics.items.PrimordialFilter.Mode;
import com.speleonautics.items.PrimordialFilter.Trait;
import net.createmod.catnip.gui.element.ScreenElement;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;

public final class PrimordialFilterScreen extends AbstractContainerScreen<PrimordialFilterMenu> {
    private static final int PANEL_WIDTH = 190;
    private static final int OUTLINE = 0xff362c24;
    private static final int INK = 0xff47392d;
    private static final int SAMPLE_X = 12;
    private static final int SAMPLE_Y = 65;
    private static final int DETAILS_X = 39;
    private static final int DETAILS_WIDTH = PANEL_WIDTH - DETAILS_X - 9;
    private final ItemStack preview = new ItemStack(ModItems.PRIMORDIAL_FILTER.get());
    private final FilterButton[] modes = new FilterButton[Mode.values().length];
    private final FilterButton[] traits = new FilterButton[Trait.values().length];
    private FilterButton match;
    private FilterButton clear;
    private CompoundTag sample = new CompoundTag();

    public PrimordialFilterScreen(PrimordialFilterMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 248;
        this.imageHeight = 216;
    }

    @Override
    protected void init() {
        super.init();
        for (Mode mode : Mode.values()) {
            this.modes[mode.ordinal()] = iconButton(mode.label(), itemIcon(modeItem(mode)), 10 + 22 * mode.ordinal(), 24,
                    () -> send(mode.ordinal()));
        }
        for (Trait trait : Trait.values()) {
            this.traits[trait.ordinal()] = iconButton(Component.empty(), traitIcon(trait), DETAILS_X + 22 * trait.ordinal(), 64,
                    () -> send(PrimordialFilterMenu.TOGGLE_TRAIT + trait.ordinal()));
        }
        this.match = iconButton(label("all"), AllIcons.I_WHITELIST_AND, 10, 93,
                () -> send(PrimordialFilterMenu.TOGGLE_ANY));
        this.clear = iconButton(label("clear"), AllIcons.I_TRASH, 136, 93,
                () -> send(PrimordialFilterMenu.CLEAR_TRAITS));
        iconButton(label("done"), AllIcons.I_CONFIRM, 160, 93, this::onClose);
    }

    private FilterButton iconButton(Component text, ScreenElement icon, int x, int y, Runnable action) {
        return addRenderableWidget(new FilterButton(this.leftPos + x, this.topPos + y, text, icon, action));
    }

    private void send(int id) {
        this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.sample = this.menu.sample();
        Mode mode = this.menu.mode();
        for (Mode choice : Mode.values()) {
            var button = this.modes[choice.ordinal()];
            button.selected = choice == mode;
            button.active = choice != mode;
        }

        int available = mode == Mode.ENTITY ? this.sample.getInt("traits") : 0;
        int selected = this.sample.getInt("selected") & available;
        for (Trait trait : Trait.values()) {
            var button = this.traits[trait.ordinal()];
            button.visible = (available & trait.bit()) != 0;
            button.selected = (selected & trait.bit()) != 0;
            if (button.visible) {
                button.describe(trait.label(this.sample));
            }
        }
        boolean any = this.sample.getBoolean("any");
        this.match.visible = available != 0;
        this.match.icon = any ? AllIcons.I_WHITELIST_OR : AllIcons.I_WHITELIST_AND;
        this.match.describe(label(any ? "any" : "all"));
        this.clear.visible = available != 0;
        this.clear.active = selected != 0;

        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        if (available == 0 && PrimordialFilter.isSampled(this.sample)
                && isHovering(DETAILS_X, 53, DETAILS_WIDTH, 34, mouseX, mouseY)) {
            graphics.renderComponentTooltip(this.font, PrimordialFilter.details(this.sample), mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        panel(graphics, this.leftPos, this.topPos, PANEL_WIDTH, 19, 0xffad8c62, 0xffddbc8a, 0xff71583e);
        panel(graphics, this.leftPos, this.topPos + 19, PANEL_WIDTH, 70, 0xffdbc5a4, 0xffeee0c5, 0xffa68a68);
        panel(graphics, this.leftPos, this.topPos + 89, PANEL_WIDTH, 27, 0xffc7b8a3, 0xffeee6d9, 0xff8c7d6b);
        graphics.fill(this.leftPos + 7, this.topPos + 48, this.leftPos + PANEL_WIDTH - 7,
                this.topPos + 49, 0xffad9373);
        panel(graphics, this.leftPos + PrimordialFilterMenu.INVENTORY_X - 8,
                this.topPos + PrimordialFilterMenu.INVENTORY_Y - 18, 176, 96, 0xffc6c6c6, 0xfff5f5f5, 0xff686868);

        well(graphics, SAMPLE_X, SAMPLE_Y);
        for (var slot : this.menu.slots) {
            if (slot.x >= 0) {
                well(graphics, slot.x, slot.y);
            }
        }
        graphics.renderFakeItem(sampleIcon(), this.leftPos + SAMPLE_X, this.topPos + SAMPLE_Y);

        graphics.pose().pushPose();
        graphics.pose().translate(this.leftPos + PANEL_WIDTH + 8, this.topPos + 33, 0);
        graphics.pose().scale(3, 3, 1);
        graphics.renderFakeItem(this.preview, 0, 0);
        graphics.pose().popPose();
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, this.title, (PANEL_WIDTH - this.font.width(this.title)) / 2, 5, INK, false);
        graphics.drawString(this.font, this.playerInventoryTitle, PrimordialFilterMenu.INVENTORY_X,
                PrimordialFilterMenu.INVENTORY_Y - 12, 0xff404040, false);
        graphics.drawString(this.font, this.menu.mode().label(), 103, 30, INK, false);

        if (this.match.visible) {
            int count = Integer.bitCount(this.sample.getInt("selected") & this.sample.getInt("traits"));
            graphics.drawString(this.font, label("selected", count), DETAILS_X, 53, INK, false);
            graphics.drawString(this.font, label(this.sample.getBoolean("any") ? "match_any" : "match_all"),
                    35, 99, INK, false);
        } else {
            int y = 54;
            for (Component detail : PrimordialFilter.details(this.sample)) {
                for (var line : this.font.split(detail, DETAILS_WIDTH)) {
                    if (y > 76) {
                        return;
                    }
                    graphics.drawString(this.font, line, DETAILS_X, y, INK, false);
                    y += 10;
                }
            }
        }
    }

    private ItemStack sampleIcon() {
        if (this.menu.mode() == Mode.ENTITY) {
            ResourceLocation species = ResourceLocation.tryParse(this.sample.getString("species"));
            if (species == null || !this.sample.contains("species")) {
                return ItemStack.EMPTY;
            }
            var egg = BuiltInRegistries.ENTITY_TYPE.getOptional(species).map(SpawnEggItem::byId).orElse(null);
            return new ItemStack(egg == null ? Items.BONE : egg);
        }
        return PrimordialFilter.isSampled(this.sample) ? new ItemStack(modeItem(this.menu.mode())) : ItemStack.EMPTY;
    }

    private static Item modeItem(Mode mode) {
        return switch (mode) {
            case ENTITY -> Items.ZOMBIE_HEAD;
            case ADDRESS -> Items.PAPER;
            case PLAYER -> Items.PLAYER_HEAD;
            case COORDINATE -> Items.COMPASS;
        };
    }

    private static ScreenElement traitIcon(Trait trait) {
        return switch (trait) {
            case SPECIES -> AllIcons.I_TARGET;
            case CATEGORY -> AllIcons.I_VIEW_SCHEDULE;
            case HOSTILE -> itemIcon(Items.IRON_SWORD);
            case BABY -> itemIcon(Items.EGG);
            case ADULT -> itemIcon(Items.BONE);
            case TAMED -> itemIcon(Items.LEAD);
        };
    }

    private static ScreenElement itemIcon(Item item) {
        ItemStack stack = new ItemStack(item);
        return (graphics, x, y) -> graphics.renderFakeItem(stack, x, y);
    }

    private static void panel(GuiGraphics graphics, int x, int y, int width, int height, int fill, int light, int shade) {
        int right = x + width;
        int bottom = y + height;
        graphics.fill(x, y, right, bottom, OUTLINE);
        graphics.fill(x + 1, y + 1, right - 1, bottom - 1, shade);
        graphics.fill(x + 1, y + 1, right - 2, bottom - 2, light);
        graphics.fill(x + 2, y + 2, right - 2, bottom - 2, fill);
    }

    private void well(GuiGraphics graphics, int x, int y) {
        int left = this.leftPos + x;
        int top = this.topPos + y;
        graphics.fill(left - 1, top - 1, left + 17, top + 17, 0xfffafafa);
        graphics.fill(left - 1, top - 1, left + 16, top + 16, 0xff53504a);
        graphics.fill(left, top, left + 16, top + 16, 0xff8b8b8b);
    }

    private static Component label(String key, Object... args) {
        return Component.translatable("gui.speleonautics.primordial_filter." + key, args);
    }

    private static final class FilterButton extends Button {
        private ScreenElement icon;
        private boolean selected;

        private FilterButton(int x, int y, Component text, ScreenElement icon, Runnable action) {
            super(x, y, 20, 20, text, button -> action.run(), DEFAULT_NARRATION);
            this.icon = icon;
            setTooltip(Tooltip.create(text));
        }

        private void describe(Component text) {
            if (!getMessage().equals(text)) {
                setMessage(text);
                setTooltip(Tooltip.create(text));
            }
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            int fill = this.selected ? 0xff39715e : this.active ? 0xff8f8c83 : 0xff716a60;
            int light = this.selected ? 0xff81b393 : 0xffd9d4c8;
            if (this.active && isHoveredOrFocused()) {
                light = 0xffffebbb;
            }
            panel(graphics, getX(), getY(), getWidth(), getHeight(), fill, light, 0xff585349);
            this.icon.render(graphics, getX() + 2, getY() + 2);
        }
    }
}
