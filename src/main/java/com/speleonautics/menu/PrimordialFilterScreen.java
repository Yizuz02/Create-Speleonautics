package com.speleonautics.menu;

import com.speleonautics.items.PrimordialFilter;
import com.speleonautics.items.PrimordialFilter.Mode;
import com.speleonautics.items.PrimordialFilter.Trait;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;

public final class PrimordialFilterScreen extends AbstractContainerScreen<PrimordialFilterMenu> {
    private static final int OUTLINE = 0xff342a21;
    private static final int INK = 0xff463122;
    private static final int SAMPLE_X = 12;
    private static final int SAMPLE_Y = 57;
    private final Button[] modes = new Button[Mode.values().length];
    private Button traitSelector;
    private Button toggleTrait;
    private Button match;
    private Button clear;
    private Trait currentTrait;

    public PrimordialFilterScreen(PrimordialFilterMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 232;
        this.imageHeight = 216;
    }

    @Override
    protected void init() {
        super.init();
        for (Mode mode : Mode.values()) {
            int width = mode == Mode.COORDINATE ? 59 : 48;
            this.modes[mode.ordinal()] = addRenderableWidget(button(mode.label(), 10 + 51 * mode.ordinal(), 23, width, 17,
                    () -> send(mode.ordinal())));
        }
        this.traitSelector = addRenderableWidget(button(Component.empty(), 38, 57, 154, 18, this::cycleTrait));
        this.toggleTrait = addRenderableWidget(button(Component.empty(), 196, 57, 22, 18, () -> {
            if (this.currentTrait != null) {
                send(PrimordialFilterMenu.TOGGLE_TRAIT + this.currentTrait.ordinal());
            }
        }));
        this.match = addRenderableWidget(button(Component.empty(), 10, 91, 138, 17,
                () -> send(PrimordialFilterMenu.TOGGLE_ANY)));
        this.clear = addRenderableWidget(button(label("clear"), 151, 91, 34, 17,
                () -> send(PrimordialFilterMenu.CLEAR_TRAITS)));
        addRenderableWidget(button(label("done"), 188, 91, 34, 17, this::onClose));
    }

    private Button button(Component text, int x, int y, int width, int height, Runnable action) {
        return Button.builder(text, button -> action.run())
                .bounds(this.leftPos + x, this.topPos + y, width, height).build();
    }

    private void send(int id) {
        this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
    }

    private List<Trait> traits(CompoundTag sample) {
        return Arrays.stream(Trait.values()).filter(trait -> (sample.getInt("traits") & trait.bit()) != 0).toList();
    }

    private void cycleTrait() {
        var available = traits(this.menu.sample());
        if (!available.isEmpty()) {
            this.currentTrait = available.get((available.indexOf(this.currentTrait) + 1) % available.size());
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        panel(graphics, 0, 0, 232, 44, 0xffd6a84f, 0xffffd98f, 0xff9b6934);
        panel(graphics, 0, 44, 232, 42, 0xffddc8a4, 0xfff3e4ca, 0xffa78a6c);
        panel(graphics, 0, 86, 232, 27, 0xffc8b99e, 0xffeee5d6, 0xff8d7a60);
        panel(graphics, 28, 116, 176, 97, 0xffc6c6c6, 0xfff5f5f5, 0xff686868);

        well(graphics, SAMPLE_X, SAMPLE_Y);
        for (var slot : this.menu.slots) {
            if (slot.x >= 0) {
                well(graphics, slot.x, slot.y);
            }
        }
        CompoundTag sample = this.menu.sample();
        ItemStack icon = sampleIcon(sample);
        if (!icon.isEmpty()) {
            graphics.renderFakeItem(icon, this.leftPos + SAMPLE_X, this.topPos + SAMPLE_Y);
        }
    }

    private void panel(GuiGraphics graphics, int x, int y, int width, int height, int fill, int highlight, int shade) {
        int left = this.leftPos + x;
        int top = this.topPos + y;
        int right = left + width;
        int bottom = top + height;
        graphics.fill(left, top, right, bottom, OUTLINE);
        graphics.fill(left + 1, top + 1, right - 1, bottom - 1, highlight);
        graphics.fill(left + 3, top + 3, right - 3, bottom - 3, fill);
        graphics.fill(left + 1, bottom - 3, right - 1, bottom - 1, shade);
        graphics.fill(right - 3, top + 1, right - 1, bottom - 1, shade);
    }

    private void well(GuiGraphics graphics, int x, int y) {
        int left = this.leftPos + x;
        int top = this.topPos + y;
        graphics.fill(left - 1, top - 1, left + 17, top + 17, 0xfffafafa);
        graphics.fill(left - 1, top - 1, left + 16, top + 16, 0xff53504a);
        graphics.fill(left, top, left + 16, top + 16, 0xff8b8b8b);
    }

    private ItemStack sampleIcon(CompoundTag sample) {
        return switch (this.menu.mode()) {
            case ENTITY -> {
                ResourceLocation species = ResourceLocation.tryParse(sample.getString("species"));
                if (species == null || !sample.contains("species")) {
                    yield ItemStack.EMPTY;
                }
                var egg = BuiltInRegistries.ENTITY_TYPE.getOptional(species).map(SpawnEggItem::byId).orElse(null);
                yield new ItemStack(egg == null ? Items.BONE : egg);
            }
            case ADDRESS -> PrimordialFilter.isSampled(sample) ? new ItemStack(Items.CHEST) : ItemStack.EMPTY;
            case PLAYER -> PrimordialFilter.isSampled(sample) ? new ItemStack(Items.PLAYER_HEAD) : ItemStack.EMPTY;
            case COORDINATE -> PrimordialFilter.isSampled(sample) ? new ItemStack(Items.COMPASS) : ItemStack.EMPTY;
        };
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, this.title, 10, 8, INK, false);
        graphics.drawString(this.font, this.playerInventoryTitle, 36, 122, 0xff404040, false);
        CompoundTag sample = this.menu.sample();
        if (this.traitSelector.visible) {
            int count = Integer.bitCount(sample.getInt("selected"));
            graphics.drawString(this.font, label("selected", count), 181, 46, INK, false);
        } else {
            int y = 54;
            for (Component detail : PrimordialFilter.details(sample)) {
                for (var line : this.font.split(detail, 177)) {
                    graphics.drawString(this.font, line, 38, y, INK, false);
                    y += 10;
                }
            }
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        CompoundTag sample = this.menu.sample();
        for (Mode mode : Mode.values()) {
            this.modes[mode.ordinal()].active = mode != this.menu.mode();
        }

        List<Trait> available = traits(sample);
        boolean showTraits = this.menu.mode() == Mode.ENTITY && !available.isEmpty();
        this.traitSelector.visible = showTraits;
        this.toggleTrait.visible = showTraits;
        this.match.visible = showTraits;
        this.clear.visible = showTraits;
        if (showTraits) {
            if (!available.contains(this.currentTrait)) {
                this.currentTrait = available.getFirst();
            }
            Component trait = this.currentTrait.label(sample);
            this.traitSelector.setMessage(Component.literal(this.font.plainSubstrByWidth(trait.getString(), 137)));
            this.traitSelector.setTooltip(Tooltip.create(label("next_trait", trait)));
            boolean selected = (sample.getInt("selected") & this.currentTrait.bit()) != 0;
            this.toggleTrait.setMessage(Component.literal(selected ? "−" : "+"));
            this.toggleTrait.setTooltip(Tooltip.create(label(selected ? "remove_trait" : "add_trait")));
            this.match.setMessage(label(sample.getBoolean("any") ? "any" : "all"));
            this.clear.active = sample.getInt("selected") != 0;
        }
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        if (showTraits && isHovering(179, 45, 50, 10, mouseX, mouseY)) {
            graphics.renderComponentTooltip(this.font, PrimordialFilter.details(sample), mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
        if (this.traitSelector.visible && this.traitSelector.isMouseOver(mouseX, mouseY) && deltaY != 0) {
            var available = traits(this.menu.sample());
            int index = available.indexOf(this.currentTrait) + (deltaY > 0 ? -1 : 1);
            this.currentTrait = available.get(Math.floorMod(index, available.size()));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, deltaX, deltaY);
    }

    private static Component label(String key, Object... args) {
        return Component.translatable("gui.speleonautics.primordial_filter." + key, args);
    }
}
