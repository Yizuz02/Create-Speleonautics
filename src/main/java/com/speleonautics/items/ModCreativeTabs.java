package com.speleonautics.items;

import com.speleonautics.Speleonautics;
import com.speleonautics.blocks.ModBlocks;
import com.speleonautics.incubator.IncubatorContent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Speleonautics.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> SPELEONAUTICS =
            TABS.register("speleonautics", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.speleonautics"))
                    .icon(() -> new ItemStack(ModItems.TREMORSAURUS_HARNESS.get()))
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.TREMORSAURUS_HARNESS.get());
                        output.accept(ModItems.TAMING_STICK.get());
                        output.accept(ModItems.PRIMORDIAL_FILTER.get());
                        output.accept(ModItems.THRUSTER_HARNESS.get());
                        output.accept(ModItems.INSULATING_RESIN.get());
                        IncubatorContent.addCreativeItems(output);
                        output.accept(ModItems.PEWEN_RUBBER.get());
                        output.accept(ModItems.PEWEN_RUBBER_BLOCK.get());
                        output.accept(ModItems.REINFORCED_BELT_CONNECTOR.get());
                    })
                    .build());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> BUILDING_BLOCKS =
            TABS.register("building_blocks", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.speleonautics.building_blocks"))
                    .icon(() -> new ItemStack(BuiltInRegistries.ITEM.get(
                            ResourceLocation.fromNamespaceAndPath(Speleonautics.MOD_ID, "cut_limestone"))))
                    .withTabsBefore(SPELEONAUTICS.getKey())
                    .displayItems((parameters, output) -> {
                        ModBlocks.CAVE_STONE_BLOCKS.forEach(block -> output.accept(block.get()));
                    })
                    .build());

    private ModCreativeTabs() {
    }
}
