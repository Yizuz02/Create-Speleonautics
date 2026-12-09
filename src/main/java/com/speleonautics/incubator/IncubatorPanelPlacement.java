package com.speleonautics.incubator;

import static com.speleonautics.incubator.IncubatorPanelBlock.FACING;

import java.util.List;
import java.util.function.Predicate;
import net.createmod.catnip.placement.IPlacementHelper;
import net.createmod.catnip.placement.PlacementOffset;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

final class IncubatorPanelPlacement implements IPlacementHelper {
    @Override
    public Predicate<ItemStack> getItemPredicate() {
        return stack -> stack.is(IncubatorContent.PANEL.get().asItem());
    }

    @Override
    public Predicate<BlockState> getStatePredicate() {
        return state -> state.is(IncubatorContent.PANEL.get());
    }

    @Override
    public PlacementOffset getOffset(Player player, Level level, BlockState anchor, BlockPos pos, BlockHitResult hit) {
        Direction facing = anchor.getValue(FACING);
        List<Direction> edges = IPlacementHelper.orderedByDistanceExceptAxis(pos, hit.getLocation(), facing.getAxis(),
                edge -> level.getBlockState(pos.relative(edge)).canBeReplaced());
        return edges.isEmpty() ? PlacementOffset.fail()
                : PlacementOffset.success(pos.relative(edges.getFirst()), placed -> placed.setValue(FACING, facing));
    }
}
