package com.speleonautics.ponder;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.speleonautics.Speleonautics;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.createmod.ponder.api.level.PonderLevel;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

final class VanillaVillagePonder {
    private static final ResourceLocation HOUSE = ResourceLocation.withDefaultNamespace(
            "structure/village/plains/houses/plains_small_house_2.nbt");

    private VanillaVillagePonder() {}

    static void placeHouse(PonderLevel level, BlockPos origin) {
        try {
            for (var cell : readHouse()) {
                level.setBlock(origin.offset(cell.pos()), cell.state(), Block.UPDATE_CLIENTS);
            }
        } catch (IOException | CommandSyntaxException error) {
            Speleonautics.LOGGER.warn("Could not show the vanilla Plains Village house in Ponder", error);
        }
    }

    // These are the placed blocks of the vanilla template, including the final states at jigsaw connectors.
    static List<HouseBlock> readHouse() throws IOException, CommandSyntaxException {
        try (var pack = ServerPacksSource.createVanillaPackSource()) {
            var resource = pack.getResource(PackType.SERVER_DATA, HOUSE);
            if (resource == null) throw new IOException("Missing vanilla structure " + HOUSE);
            try (var input = resource.get()) {
                var template = NbtIo.readCompressed(input, NbtAccounter.create(1_048_576));
                var palette = template.getList("palette", Tag.TAG_COMPOUND);
                var blocks = template.getList("blocks", Tag.TAG_COMPOUND);
                var lookup = BuiltInRegistries.BLOCK.asLookup();
                var states = new ArrayList<HouseBlock>();
                var rotation = Rotation.CLOCKWISE_90;
                for (int i = 0; i < blocks.size(); i++) {
                    var entry = blocks.getCompound(i);
                    var state = NbtUtils.readBlockState(lookup, palette.getCompound(entry.getInt("state")));
                    if (state.is(Blocks.JIGSAW)) {
                        state = BlockStateParser.parseForBlock(lookup, entry.getCompound("nbt").getString("final_state"), false)
                                .blockState();
                    }
                    if (state.isAir() || state.is(Blocks.STRUCTURE_VOID)) continue;
                    var coords = entry.getList("pos", Tag.TAG_INT);
                    var position = new BlockPos(coords.getInt(0), coords.getInt(1), coords.getInt(2));
                    position = StructureTemplate.transform(position, Mirror.NONE, rotation, BlockPos.ZERO);
                    states.add(new HouseBlock(position, state.rotate(rotation)));
                }
                return states;
            }
        }
    }

    record HouseBlock(BlockPos pos, BlockState state) {}
}
