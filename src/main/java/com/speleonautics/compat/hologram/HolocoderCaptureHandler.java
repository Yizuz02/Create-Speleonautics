package com.speleonautics.compat.hologram;

import com.speleonautics.Speleonautics;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = Speleonautics.MOD_ID)
public final class HolocoderCaptureHandler {
    private static final ResourceLocation HOLOCODER =
            ResourceLocation.fromNamespaceAndPath("alexscaves", "holocoder");
    private static final ResourceLocation HOLOGRAM_PROJECTOR =
            ResourceLocation.fromNamespaceAndPath("alexscaves", "hologram_projector");

    private static final int MAX_BLOCKS = 4096;
    private static final double TARGET_SIZE = 6.0;

    private HolocoderCaptureHandler() {
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        final Player player = event.getEntity();
        if (player.isShiftKeyDown() || event.getLevel().isClientSide()) {
            return;
        }

        final ItemStack stack = event.getItemStack();
        if (!isHolocoder(stack)) {
            return;
        }

        final Level level = event.getLevel();
        if (isBlock(level, event.getPos(), HOLOGRAM_PROJECTOR)) {
            // Let Alex's Caves bind the projector instead of capturing it as a structure.
            return;
        }

        final SubLevel subLevel = Sable.HELPER.getContaining(level, event.getPos());
        if (!(subLevel instanceof ServerSubLevel serverSubLevel)) {
            return;
        }

        final HologramStructure structure = capture(serverSubLevel);
        if (structure == null) {
            return;
        }

        bind(player, stack, structure);
        player.swing(event.getHand());
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    private static boolean isHolocoder(ItemStack stack) {
        return stack.getItemHolder()
                .unwrapKey()
                .map(key -> key.location().equals(HOLOCODER))
                .orElse(false);
    }

    private static boolean isBlock(Level level, BlockPos pos, ResourceLocation id) {
        return level.getBlockState(pos)
                .getBlockHolder()
                .unwrapKey()
                .map(key -> key.location().equals(id))
                .orElse(false);
    }

    private static HologramStructure capture(ServerSubLevel subLevel) {
        final List<BlockState> palette = new ArrayList<>();
        final List<BlockPos> blocks = new ArrayList<>();
        final List<CompoundTag> blockEntityData = new ArrayList<>();
        final Set<BlockPos> seen = new HashSet<>();

        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;

        for (PlotChunkHolder holder : subLevel.getPlot().getLoadedChunks()) {
            final BoundingBox3ic bounds = holder.getBoundingBox();
            if (bounds == null) {
                continue;
            }

            final int baseX = holder.getPos().getMinBlockX();
            final int baseZ = holder.getPos().getMinBlockZ();

            for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
                for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
                    for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                        final BlockPos pos = new BlockPos(baseX + x, y, baseZ + z);
                        final BlockState state = subLevel.getLevel().getBlockState(pos);
                        if (state.isAir() || !seen.add(pos)) {
                            continue;
                        }

                        if (blocks.size() >= MAX_BLOCKS) {
                            Speleonautics.LOGGER.warn(
                                    "Sub-level {} exceeds {} blocks; capturing a partial hologram",
                                    subLevel.getUniqueId(),
                                    MAX_BLOCKS);
                            return null;
                        }

                        palette.add(state);
                        blocks.add(pos);

                        CompoundTag blockEntityTag = null;
                        if (state.hasBlockEntity()) {
                            final BlockEntity blockEntity = subLevel.getLevel().getBlockEntity(pos);
                            if (blockEntity != null) {
                                blockEntityTag = blockEntity.saveWithFullMetadata(
                                        subLevel.getLevel().registryAccess());
                            }
                        }
                        blockEntityData.add(blockEntityTag);

                        minX = Math.min(minX, pos.getX());
                        minY = Math.min(minY, pos.getY());
                        minZ = Math.min(minZ, pos.getZ());
                        maxX = Math.max(maxX, pos.getX());
                        maxY = Math.max(maxY, pos.getY());
                        maxZ = Math.max(maxZ, pos.getZ());
                    }
                }
            }
        }

        if (blocks.isEmpty()) {
            return null;
        }

        final List<BlockPos> relative = new ArrayList<>(blocks.size());
        for (BlockPos pos : blocks) {
            relative.add(new BlockPos(pos.getX() - minX, pos.getY() - minY, pos.getZ() - minZ));
        }

        final int sizeX = maxX - minX + 1;
        final int sizeY = maxY - minY + 1;
        final int sizeZ = maxZ - minZ + 1;
        final double largest = Math.max(sizeX, Math.max(sizeY, sizeZ));
        final float scale = largest > TARGET_SIZE ? (float) (TARGET_SIZE / largest) : 1.0F;

        return new HologramStructure(palette, relative, blockEntityData, sizeX, sizeY, sizeZ, scale);
    }

    private static void bind(Player player, ItemStack stack, HologramStructure structure) {
        final CompoundTag boundTag = new CompoundTag();
        boundTag.putString("id", com.speleonautics.entities.ModEntities.HOLOGRAM_STRUCTURE_ID.toString());
        boundTag.put(HologramStructureEntity.STRUCTURE_KEY, structure.save());

        final CompoundTag root = new CompoundTag();
        root.putUUID("BoundEntityUUID", UUID.randomUUID());
        root.put("BoundEntityTag", boundTag);

        final ItemStack bound = new ItemStack(stack.getItem());
        bound.set(DataComponents.CUSTOM_DATA, CustomData.of(root));

        stack.shrink(1);
        if (!player.addItem(bound)) {
            player.drop(bound, false);
        }
    }
}
