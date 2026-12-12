package com.speleonautics.blocks;

import com.simibubi.create.content.decoration.palettes.ConnectedPillarBlock;
import com.speleonautics.Speleonautics;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(Registries.BLOCK, Speleonautics.MOD_ID);
    public static final DeferredHolder<Block, Block> HARNESS_PANEL =
            BLOCKS.register("harness_panel", HarnessPanelBlock::new);
    public static final DeferredHolder<Block, PewenRubberBlock> PEWEN_RUBBER_BLOCK =
            BLOCKS.register("pewen_rubber_block", () -> new PewenRubberBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BROWN).strength(0.8F).sound(SoundType.WOOL)));
    public static final DeferredHolder<Block, ThrusterHarnessBlock> THRUSTER_HARNESS =
            BLOCKS.register("thruster_harness", ThrusterHarnessBlock::new);
    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ThrusterHarnessBlock.StoredHarness>> THRUSTER_HARNESS_STORAGE =
            Speleonautics.BLOCK_ENTITIES.register("thruster_harness",
                    () -> BlockEntityType.Builder.of(ThrusterHarnessBlock.StoredHarness::new, THRUSTER_HARNESS.get()).build(null));

    public static final List<DeferredHolder<Block, ? extends Block>> CAVE_STONE_BLOCKS;
    static final List<StoneFamily> CAVE_STONE_FAMILIES;

    static {
        List<DeferredHolder<Block, ? extends Block>> blocks = new ArrayList<>();
        CAVE_STONE_FAMILIES = List.of(
                registerFamily(blocks, Cave.PRIMORDIAL_CAVES, "limestone", "dripstone", ModBlocks::limestoneProperties),
                registerFamily(blocks, Cave.MAGNETIC_CAVES, "galena", "asurine"),
                registerFamily(blocks, Cave.MAGNETIC_CAVES, "packed_galena", "andesite"),
                registerFamily(blocks, Cave.PRIMORDIAL_CAVES, "flood_basalt", "scorchia"),
                registerFamily(blocks, Cave.TOXIC_CAVES, "radrock", "veridium"),
                registerFamily(blocks, Cave.ABYSSAL_CHASM, "abyssmarine", "deepslate"),
                registerFamily(blocks, Cave.FORLORN_HOLLOWS, "guanostone", "ochrum"),
                registerFamily(blocks, Cave.FORLORN_HOLLOWS, "coprolith", "granite"),
                registerFamily(blocks, Cave.FORLORN_HOLLOWS, "porous_coprolith", "scoria"));
        CAVE_STONE_BLOCKS = List.copyOf(blocks);
    }

    private ModBlocks() {
    }

    public static List<DeferredHolder<Block, ? extends Block>> caveStoneBlocks(Cave cave) {
        return CAVE_STONE_FAMILIES.stream()
                .filter(family -> family.cave() == cave)
                .flatMap(family -> family.blocks().stream())
                .toList();
    }

    @SuppressWarnings("deprecation") // The source's default sound can be read during registration without a world.
    private static StoneFamily registerFamily(List<DeferredHolder<Block, ? extends Block>> blocks, Cave cave, String name,
            String template) {
        ResourceLocation sourceId = ResourceLocation.fromNamespaceAndPath("alexscaves", name);
        return registerFamily(blocks, cave, name, template, () -> {
            Block source = BuiltInRegistries.BLOCK.getOptional(sourceId)
                    .orElseThrow(() -> new IllegalStateException("Missing cave stone " + sourceId));
            return BlockBehaviour.Properties.of().mapColor(source.defaultMapColor())
                    .strength(source.defaultDestroyTime(), source.getExplosionResistance())
                    .sound(source.defaultBlockState().getSoundType())
                    .requiresCorrectToolForDrops();
        });
    }

    private static StoneFamily registerFamily(List<DeferredHolder<Block, ? extends Block>> blocks, Cave cave, String name,
            String template, Supplier<BlockBehaviour.Properties> properties) {
        int firstBlock = blocks.size();
        String cut = "cut_" + name;
        String polished = "polished_" + cut;
        String cutBrick = cut + "_brick";
        String smallBrick = "small_" + name + "_brick";
        registerStoneStyle(blocks, cut, cut, properties);
        registerStoneStyle(blocks, polished, polished, properties);
        registerStoneStyle(blocks, cutBrick + "s", cutBrick, properties);
        registerStoneStyle(blocks, smallBrick + "s", smallBrick, properties);
        var layered = BLOCKS.register("layered_" + name, () -> new Block(properties.get()));
        var pillar = BLOCKS.register(cut + "_pillar", () -> new ConnectedPillarBlock(properties.get()));
        blocks.add(layered);
        blocks.add(pillar);
        return new StoneFamily(cave, name, template, layered, pillar,
                List.copyOf(blocks.subList(firstBlock, blocks.size())));
    }

    private static void registerStoneStyle(List<DeferredHolder<Block, ? extends Block>> blocks, String full, String shape,
            Supplier<BlockBehaviour.Properties> properties) {
        var base = BLOCKS.register(full, () -> new Block(properties.get()));
        blocks.add(base);
        blocks.add(BLOCKS.register(shape + "_stairs", () -> new StairBlock(base.get().defaultBlockState(), properties.get())));
        blocks.add(BLOCKS.register(shape + "_slab", () -> new SlabBlock(properties.get())));
        blocks.add(BLOCKS.register(shape + "_wall", () -> new WallBlock(properties.get())));
    }

    private static BlockBehaviour.Properties limestoneProperties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_YELLOW).requiresCorrectToolForDrops()
                .strength(1.2F, 4.5F).sound(SoundType.DRIPSTONE_BLOCK);
    }

    record StoneFamily(Cave cave, String name, String template, DeferredHolder<Block, Block> layered,
            DeferredHolder<Block, ConnectedPillarBlock> pillar, List<DeferredHolder<Block, ? extends Block>> blocks) {
    }
}
