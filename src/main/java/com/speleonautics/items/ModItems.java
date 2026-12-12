package com.speleonautics.items;

import com.speleonautics.Speleonautics;
import com.speleonautics.blocks.ModBlocks;
import com.speleonautics.belt.ReinforcedBeltConnectorItem;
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
    public static final DeferredHolder<Item, ThrusterHarnessItem> THRUSTER_HARNESS = ITEMS.register(
            ModBlocks.THRUSTER_HARNESS.getId().getPath(),
            () -> new ThrusterHarnessItem(ModBlocks.THRUSTER_HARNESS.get(), new Item.Properties().stacksTo(1)));
    public static final DeferredHolder<Item, Item> INSULATING_RESIN = ITEMS.register(
            "insulating_resin", () -> new Item(new Item.Properties()));
    public static final DeferredHolder<Item, Item> PEWEN_RUBBER = ITEMS.register(
            "pewen_rubber", () -> new Item(new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> PEWEN_RUBBER_BLOCK = ITEMS.register(
            ModBlocks.PEWEN_RUBBER_BLOCK.getId().getPath(),
            () -> new BlockItem(ModBlocks.PEWEN_RUBBER_BLOCK.get(), new Item.Properties()));
    public static final DeferredHolder<Item, ReinforcedBeltConnectorItem> REINFORCED_BELT_CONNECTOR = ITEMS.register(
            "reinforced_belt_connector", () -> new ReinforcedBeltConnectorItem(new Item.Properties()));

    static {
        for (var block : ModBlocks.CAVE_STONE_BLOCKS) {
            ITEMS.register(block.getId().getPath(), () -> new BlockItem(block.get(), new Item.Properties()));
        }
    }

    private ModItems() {
    }
}
