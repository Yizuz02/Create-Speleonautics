package com.speleonautics.items;

import com.speleonautics.Speleonautics;
import com.speleonautics.blocks.ModBlocks;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, Speleonautics.MOD_ID);

    public static final DeferredHolder<Item, HarnessItem> TREMORSAURUS_HARNESS = ITEMS.register(
            "tremorsaurus_harness", () -> new HarnessItem(new Item.Properties().stacksTo(1)));
    public static final DeferredHolder<Item, TamingStickItem> TAMING_STICK = ITEMS.register(
            "taming_stick", () -> new TamingStickItem(new Item.Properties().stacksTo(1)));
    public static final DeferredHolder<Item, BlockItem> HARNESS_PANEL = ITEMS.register(
            ModBlocks.HARNESS_PANEL.getId().getPath(),
            () -> new BlockItem(ModBlocks.HARNESS_PANEL.get(), new Item.Properties()));

    public static final DeferredHolder<Item, PrimordialFilter> PRIMORDIAL_FILTER = ITEMS.register(
            "primordial_filter", () -> new PrimordialFilter(new Item.Properties().stacksTo(1)));

    private ModItems() {
    }
}
