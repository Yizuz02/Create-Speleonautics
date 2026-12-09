package com.speleonautics.incubator;

import com.simibubi.create.api.equipment.goggles.IProxyHoveringInformation;
import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.fluids.FluidUtil;

final class HumidityFanBlock extends HorizontalKineticBlock implements IBE<HumidityFanBlockEntity>, IProxyHoveringInformation {
    HumidityFanBlock() {
        super(Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(2, 6).sound(SoundType.COPPER).noOcclusion());
        registerDefaultState(defaultBlockState().setValue(HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override
    public BlockPos getInformationSource(Level level, BlockPos pos, BlockState state) {
        var nest = IncubatorStructure.fanController(level, pos, outlet(state));
        return nest == null ? pos : nest.getBlockPos();
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (!context.replacingClickedOnBlock()) {
            Direction clickedFace = context.getClickedFace();
            BlockState neighbor = context.getLevel().getBlockState(context.getClickedPos().relative(clickedFace.getOpposite()));
            if (neighbor.getBlock() instanceof IncubatorPanelBlock) {
                Direction outside = neighbor.getValue(IncubatorPanelBlock.FACING);
                if (outside.getAxis().isHorizontal() && clickedFace.getAxis() != outside.getAxis()) {
                    return defaultBlockState().setValue(HORIZONTAL_FACING, outside.getOpposite());
                }
            }
        }
        return super.getStateForPlacement(context);
    }

    static Direction outlet(BlockState state) {
        return state.getValue(HORIZONTAL_FACING);
    }

    static boolean isFluidSide(BlockState state, Direction face) {
        return face.getAxis() != outlet(state).getAxis();
    }

    @Override
    public Class<HumidityFanBlockEntity> getBlockEntityClass() {
        return HumidityFanBlockEntity.class;
    }

    @Override
    public BlockEntityType<HumidityFanBlockEntity> getBlockEntityType() {
        return IncubatorContent.FAN_ENTITY.get();
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return outlet(state).getAxis();
    }

    @Override
    public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
        return face == outlet(state).getOpposite();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (isFluidSide(state, hit.getDirection()) && getBlockEntity(level, pos) instanceof HumidityFanBlockEntity fan
                && FluidUtil.getFluidHandler(stack).isPresent()) {
            if (level.isClientSide || FluidUtil.interactWithFluidHandler(player, hand, fan.tank())) {
                return ItemInteractionResult.sidedSuccess(level.isClientSide);
            }
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }
}
