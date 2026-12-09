package com.speleonautics.incubator;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

class CookedEggBlock extends Block {
    private static final VoxelShape CLUTCH = box(1, 0, 1, 15, 7, 15);
    final Species species;
    private final VoxelShape shape;

    CookedEggBlock(Species species) {
        super(Properties.of().strength(0.5F).sound(SoundType.METAL).noOcclusion());
        this.species = species;
        int offset = (16 - species.width) / 2;
        shape = box(offset, 0, offset, 16 - offset, species.height, 16 - offset);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Species.count(state) > 1 ? CLUTCH : shape;
    }

    static final class Clutch extends CookedEggBlock {
        Clutch(Species species) {
            super(species);
            registerDefaultState(defaultBlockState().setValue(BlockStateProperties.EGGS, 1));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(BlockStateProperties.EGGS);
        }

        @Override
        protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
            return (context.getItemInHand().is(asItem()) && Species.count(state) < 4)
                    || super.canBeReplaced(state, context);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            BlockState state = context.getLevel().getBlockState(context.getClickedPos());
            return state.is(this) ? state.setValue(BlockStateProperties.EGGS, Math.min(4, Species.count(state) + 1))
                    : defaultBlockState();
        }
    }
}
