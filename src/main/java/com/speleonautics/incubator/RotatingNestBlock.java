package com.speleonautics.incubator;

import com.simibubi.create.content.kinetics.base.KineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

final class RotatingNestBlock extends KineticBlock implements IBE<RotatingNestBlockEntity> {
    private static final VoxelShape SHAPE = Shapes.or(box(0, 0, 0, 16, 3, 16),
            box(5, 3, 5, 11, 13, 11), box(1, 13, 1, 15, 16, 15));

    RotatingNestBlock() {
        super(Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(2, 6).sound(SoundType.COPPER).noOcclusion());
    }

    @Override
    public Class<RotatingNestBlockEntity> getBlockEntityClass() {
        return RotatingNestBlockEntity.class;
    }

    @Override
    public BlockEntityType<RotatingNestBlockEntity> getBlockEntityType() {
        return IncubatorContent.NEST_ENTITY.get();
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return Direction.Axis.Y;
    }

    @Override
    public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
        return face == Direction.DOWN;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof RotatingNestBlockEntity nest ? nest.comparator() : 0;
    }
}
