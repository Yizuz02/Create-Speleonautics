package com.speleonautics.incubator;

import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.api.registry.CreateRegistries;
import com.simibubi.create.api.stress.BlockStressValues;
import com.speleonautics.Speleonautics;
import com.speleonautics.blocks.ModBlocks;
import com.speleonautics.items.ModItems;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class IncubatorContent {
    private static final DeferredRegister<MobEffect> EFFECTS =
            DeferredRegister.create(Registries.MOB_EFFECT, Speleonautics.MOD_ID);
    private static final DeferredRegister<DisplaySource> DISPLAYS =
            DeferredRegister.create(CreateRegistries.DISPLAY_SOURCE, Speleonautics.MOD_ID);

    public static final DeferredHolder<Block, Block> CASING = ModBlocks.BLOCKS.register("incubator_casing", IncubatorCasingBlock::new);
    public static final DeferredHolder<Block, Block> PANEL = ModBlocks.BLOCKS.register("incubator_panel", IncubatorPanelBlock::new);
    public static final DeferredHolder<Block, Block> NEST = ModBlocks.BLOCKS.register("rotating_nest", RotatingNestBlock::new);
    public static final DeferredHolder<Block, Block> FAN = ModBlocks.BLOCKS.register("humidity_fan", HumidityFanBlock::new);
    private static final Map<Species, DeferredHolder<Block, CookedEggBlock>> COOKED = new EnumMap<>(Species.class);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RotatingNestBlockEntity>> NEST_ENTITY =
            Speleonautics.BLOCK_ENTITIES.register("rotating_nest",
                    () -> BlockEntityType.Builder.of(RotatingNestBlockEntity::new, NEST.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HumidityFanBlockEntity>> FAN_ENTITY =
            Speleonautics.BLOCK_ENTITIES.register("humidity_fan",
                    () -> BlockEntityType.Builder.of(HumidityFanBlockEntity::new, FAN.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<IncubatorDoorBlockEntity>> DOOR_ENTITY =
            Speleonautics.BLOCK_ENTITIES.register("incubator_panel",
                    () -> BlockEntityType.Builder.of(IncubatorDoorBlockEntity::new, PANEL.get()).build(null));

    static final DeferredHolder<MobEffect, MobEffect> IMPRINTABLE =
            EFFECTS.register("imprintable", () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xD78665) {});
    private static final Map<IncubatorDisplaySource.Reading, DeferredHolder<DisplaySource, DisplaySource>> SOURCES =
            new EnumMap<>(IncubatorDisplaySource.Reading.class);

    static {
        registerItem(CASING);
        registerItem(PANEL);
        registerItem(NEST);
        registerItem(FAN);
        for (Species species : Species.values()) {
            var cooked = ModBlocks.BLOCKS.register(species.cookedId(), () ->
                    species.multiple() ? new CookedEggBlock.Clutch(species) : new CookedEggBlock(species));
            COOKED.put(species, cooked);
            ModItems.ITEMS.register(species.cookedId(), () -> new BlockItem(cooked.get(),
                    new Item.Properties().stacksTo(species.stackSize).food(new FoodProperties.Builder()
                            .nutrition(species.nutrition).saturationModifier(species.saturation).build())));
        }
        for (var reading : IncubatorDisplaySource.Reading.values()) {
            SOURCES.put(reading, DISPLAYS.register("incubator_" + reading.id(), () -> new IncubatorDisplaySource(reading)));
        }
    }

    public static void register(IEventBus bus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, IncubatorConfig.SPEC, "speleonautics-incubator.toml");
        EFFECTS.register(bus);
        DISPLAYS.register(bus);
        bus.addListener(IncubatorContent::registerCapabilities);
        bus.addListener(IncubatorContent::setup);
    }

    public static void addCreativeItems(CreativeModeTab.Output output) {
        output.accept(CASING.get());
        output.accept(PANEL.get());
        output.accept(NEST.get());
        output.accept(FAN.get());
        COOKED.values().forEach(block -> output.accept(block.get()));
    }

    private static void registerItem(DeferredHolder<Block, Block> block) {
        ModItems.ITEMS.register(block.getId().getPath(), () -> new BlockItem(block.get(), new Item.Properties()));
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, FAN_ENTITY.get(),
                (fan, side) -> side == null || HumidityFanBlock.isFluidSide(fan.getBlockState(), side) ? fan.tank() : null);
    }

    private static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            BlockStressValues.IMPACTS.register(NEST.get(), () -> IncubatorConfig.safe(IncubatorConfig.NEST_STRESS));
            BlockStressValues.IMPACTS.register(FAN.get(), () -> IncubatorConfig.safe(IncubatorConfig.FAN_STRESS));
            for (var holder : SOURCES.values()) {
                DisplaySource.BY_BLOCK.add(NEST.get(), holder.get());
                DisplaySource.BY_BLOCK.add(PANEL.get(), holder.get());
            }
        });
    }

    static Block cooked(Species species) {
        return COOKED.get(species).get();
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Speleonautics.MOD_ID, path);
    }

    private IncubatorContent() {
    }
}
