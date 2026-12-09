package com.speleonautics.incubator;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.api.equipment.goggles.IProxyHoveringInformation;
import com.simibubi.create.AllShapes;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.equipment.wrench.WrenchItem;
import com.simibubi.create.foundation.block.ProperWaterloggedBlock;
import net.createmod.catnip.math.VoxelShaper;
import net.createmod.catnip.placement.PlacementHelpers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class IncubatorPanelBlock extends BaseEntityBlock implements IWrenchable, ProperWaterloggedBlock, IProxyHoveringInformation {
    private static final MapCodec<IncubatorPanelBlock> CODEC = MapCodec.unit(IncubatorPanelBlock::new);
    static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final BooleanProperty ACCESS = BooleanProperty.create("access_panel");
    static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    private static final int PLACEMENT_HELPER = PlacementHelpers.register(new IncubatorPanelPlacement());
    // Selection follows the folded leaves and their hinge in the retracted model.
    private static final VoxelShaper FOLDED_SHAPE = VoxelShaper.forDirectional(
            Shapes.or(box(0, 14, 2, 16, 16, 10), box(6, 14, 0, 10, 16, 2)), Direction.SOUTH);
    private static final VoxelShaper LOWER_FOLDED_SHAPE = VoxelShaper.forHorizontal(
            Shapes.or(box(0, 0, 2, 16, 2, 10), box(6, 0, 0, 10, 2, 2)), Direction.SOUTH);

    @Override
    protected MapCodec<IncubatorPanelBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(ACCESS) ? new IncubatorDoorBlockEntity(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide && state.getValue(ACCESS)
                ? createTickerHelper(type, IncubatorContent.DOOR_ENTITY.get(), IncubatorDoorBlockEntity::tick) : null;
    }

    IncubatorPanelBlock() {
        super(Properties.of().strength(1.5F, 4).sound(SoundType.COPPER).noOcclusion());
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.UP).setValue(ACCESS, false)
                .setValue(OPEN, false).setValue(POWERED, false).setValue(WATERLOGGED, false));
    }

    @Override
    public BlockPos getInformationSource(Level level, BlockPos pos, BlockState state) {
        var nest = IncubatorStructure.panelController(level, pos, state);
        return nest == null ? pos : nest.getBlockPos();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ACCESS, OPEN, POWERED, WATERLOGGED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return withWater(defaultBlockState().setValue(FACING, context.getNearestLookingDirection().getOpposite()), context);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return fluidState(state);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor,
            LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        updateWater(level, state, pos);
        return state;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Direction facing = state.getValue(FACING);
        if (!isOpen(state)) return AllShapes.CASING_3PX.get(facing);
        boolean lower = level.getBlockEntity(pos) instanceof IncubatorDoorBlockEntity
                && IncubatorDoorBlockEntity.foldsDown(level, pos, state);
        return (lower ? LOWER_FOLDED_SHAPE : FOLDED_SHAPE).get(facing);
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState neighbor, Direction side) {
        return side.getAxis() != state.getValue(FACING).getAxis() && connects(state, neighbor)
                || super.skipRendering(state, neighbor, side);
    }

    public static boolean connects(BlockState state, BlockState neighbor) {
        return state.getBlock() instanceof IncubatorPanelBlock && neighbor.is(state.getBlock())
                && !state.getValue(ACCESS) && !neighbor.getValue(ACCESS)
                && state.getValue(FACING) == neighbor.getValue(FACING);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return isOpen(state) ? Shapes.empty() : AllShapes.CASING_3PX.get(state.getValue(FACING));
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return isOpen(state);
    }

    private static boolean isOpen(BlockState state) {
        return state.getValue(ACCESS) && state.getValue(OPEN);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (!level.isClientSide) {
            boolean access = !state.getValue(ACCESS);
            BlockState updated = state.setValue(ACCESS, access).setValue(OPEN, false).setValue(POWERED, false);
            level.setBlockAndUpdate(pos, updated);
            if (access) IncubatorDoors.configured(level, pos, updated);
            IWrenchable.playRotateSound(level, pos);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        var helper = PlacementHelpers.get(PLACEMENT_HELPER);
        if (helper.matchesItem(stack)) {
            if (!player.isShiftKeyDown() && player.mayBuild()) {
                helper.getOffset(player, level, state, pos, hit).placeInWorld(level, (BlockItem) stack.getItem(), player, hand, hit);
                return ItemInteractionResult.SUCCESS;
            }
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (stack.getItem() instanceof WrenchItem) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        if (!state.getValue(ACCESS)) return InteractionResult.PASS;
        if (!level.isClientSide) IncubatorDoors.manual(level, pos, state);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        RotatingNestBlockEntity nest = IncubatorStructure.panelController(level, pos, state);
        return nest == null ? 0 : nest.comparator();
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos from,
            boolean moving) {
        if (!level.isClientSide && state.getValue(ACCESS)) IncubatorDoors.redstone(level, pos, state);
    }

}
