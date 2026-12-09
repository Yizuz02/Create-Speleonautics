package com.speleonautics.incubator;

import com.simibubi.create.api.equipment.goggles.IProxyHoveringInformation;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;

final class IncubatorCasingBlock extends Block implements IWrenchable, IProxyHoveringInformation {
    static final BooleanProperty ROOF = BooleanProperty.create("roof");

    IncubatorCasingBlock() {
        super(Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(2, 6).sound(SoundType.COPPER));
        registerDefaultState(defaultBlockState().setValue(ROOF, false));
    }

    @Override
    public BlockPos getInformationSource(Level level, BlockPos pos, BlockState state) {
        var nest = IncubatorStructure.casingController(level, pos);
        return nest == null ? pos : nest.getBlockPos();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ROOF);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        boolean roof = context.getClickedFace() == Direction.DOWN
                || (context.getClickedFace().getAxis().isHorizontal()
                && context.getClickLocation().y - context.getClickedPos().getY() > 0.5);
        return defaultBlockState().setValue(ROOF, roof);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        if (!context.getLevel().isClientSide) {
            context.getLevel().setBlockAndUpdate(context.getClickedPos(), state.cycle(ROOF));
            IWrenchable.playRotateSound(context.getLevel(), context.getClickedPos());
        }
        return InteractionResult.SUCCESS;
    }
}
