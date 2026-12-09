package com.speleonautics.blocks;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.ProperWaterloggedBlock;
import com.speleonautics.compat.subterranodon.ThrusterFuel;
import com.speleonautics.items.ThrusterHarnessItem;
import java.util.List;
import net.createmod.catnip.math.VoxelShaper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

public final class ThrusterHarnessBlock extends Block implements EntityBlock, ProperWaterloggedBlock, IWrenchable {
    private static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private static final VoxelShaper HARNESS_SHAPE = VoxelShaper.forHorizontal(Shapes.or(
            engineShape(false), engineShape(true),
            cableShape(4.15, 17.92), cableShape(7.15, 17.92), cableShape(10.15, 18.083),
            box(6, 4, 0.15, 10, 8, 1.15),
            box(5, 3, 1.15, 11, 9, 3.15),
            box(4, 2, 3.15, 12, 11, 11.15),
            box(3, 2, 11.15, 13, 10, 17.15),
            box(4, 2, 17.15, 12, 10, 19.15),
            box(3, 10, 11.15, 7, 11, 13.15),
            box(9, 10, 11.15, 13, 11, 13.15),
            box(2, 10, 13.15, 7, 13, 18.15),
            box(9, 10, 13.15, 14, 13, 18.15),
            box(5, 11, 4.15, 11, 12, 10.15),
            box(6, 11, 10.15, 10, 12, 12.15)), Direction.NORTH);

    ThrusterHarnessBlock() {
        super(Properties.of().strength(2, 6).sound(SoundType.METAL).noOcclusion().requiresCorrectToolForDrops());
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, WATERLOGGED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return withWater(defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()), context);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return fluidState(state);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level,
            BlockPos pos, BlockPos neighborPos) {
        updateWater(level, state, pos);
        return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return HARNESS_SHAPE.get(state.getValue(FACING));
    }

    private static VoxelShape engineShape(boolean mirror) {
        return Shapes.or(
                engineBox(mirror, -8, 5, -18.85, -2, 11, -9.85),
                engineBox(mirror, -10, 3, -9.85, 0, 13, -5.85),
                engineBox(mirror, -13, 0, -5.85, 3, 16, -2.85),
                engineBox(mirror, -12, 1, -2.85, 2, 15, 1.15),
                engineBox(mirror, -13, 0, 1.15, 3, 16, 17.15),
                engineBox(mirror, -12, 1, 17.15, 2, 15, 23.15),
                // The rear nozzle is hollow beyond the housing.
                engineBox(mirror, -11, 2, 23.15, 1, 3, 31.15),
                engineBox(mirror, -11, 13, 23.15, 1, 14, 31.15),
                engineBox(mirror, -11, 3, 23.15, -10, 13, 31.15),
                engineBox(mirror, 0, 3, 23.15, 1, 13, 31.15));
    }

    private static VoxelShape engineBox(boolean mirror, double minX, double minY, double minZ,
            double maxX, double maxY, double maxZ) {
        return mirror ? box(16 - maxX, minY, minZ, 16 - minX, maxY, maxZ)
                : box(minX, minY, minZ, maxX, maxY, maxZ);
    }

    private static VoxelShape cableShape(double z, double top) {
        return Shapes.or(
                box(3.42, 10.84, z, 4.78, 14.94, z + 1),
                box(-0.89, 14.65, z - 0.1, 4.54, top, z + 1.1),
                box(11.19, 10.69, z - 0.1, 12.55, 15.08, z + 1.09),
                box(11.43, 14.5, z - 0.11, 16.85, top, z + 1.35));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StoredHarness(pos, state);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlocks.THRUSTER_HARNESS_STORAGE.get(),
                (storage, side) -> storage.tank);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (level.getBlockEntity(pos) instanceof StoredHarness storage) {
            storage.setChanged();
            if (!level.isClientSide) {
                level.sendBlockUpdated(pos, state, state, UPDATE_CLIENTS);
            }
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || !player.mayBuild() || player instanceof FakePlayer
                || !level.mayInteract(player, pos)) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server) {
            if (NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(server, pos, state, player)).isCanceled()) {
                return InteractionResult.FAIL;
            }
            ItemStack harness = storedStack(level, pos);
            if (!level.removeBlock(pos, false)) {
                return InteractionResult.FAIL;
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, harness);
            level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.75F, 1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult hit, LevelReader level, BlockPos pos, Player player) {
        return storedStack(level, pos);
    }

    private ItemStack storedStack(BlockGetter level, BlockPos pos) {
        ItemStack stack = new ItemStack(this);
        if (level.getBlockEntity(pos) instanceof StoredHarness storage) {
            stack.applyComponents(storage.collectComponents());
        }
        return stack;
    }

    static final class StoredHarness extends BlockEntity implements IHaveGoggleInformation {
        private final IFluidHandler tank = new FuelTank();

        StoredHarness(BlockPos pos, BlockState state) {
            super(ModBlocks.THRUSTER_HARNESS_STORAGE.get(), pos, state);
        }

        @Override
        public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
            return containedFluidTooltip(tooltip, sneaking, tank);
        }

        private FluidStack storedFuel() {
            return components().getOrDefault(ThrusterHarnessItem.FUEL.get(), SimpleFluidContent.EMPTY).copy();
        }

        private void storeFuel(FluidStack fuel) {
            // The same component is used by placement, pickup, drops, and the equipped item.
            var fuelComponent = ThrusterHarnessItem.FUEL.get();
            var updated = DataComponentMap.builder().addAll(components().filter(type -> type != fuelComponent));
            if (!fuel.isEmpty()) {
                updated.set(fuelComponent, SimpleFluidContent.copyOf(fuel));
            }
            setComponents(updated.build());
            setChanged();
            if (level instanceof ServerLevel server) {
                BlockState state = getBlockState();
                server.sendBlockUpdated(worldPosition, state, state, UPDATE_CLIENTS);
            }
        }

        @Override
        public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
            CompoundTag tag = saveWithoutMetadata(registries);
            // A drained harness must send an explicit empty map to clear the client tooltip.
            if (!tag.contains("components")) {
                tag.put("components", new CompoundTag());
            }
            return tag;
        }

        @Override
        public ClientboundBlockEntityDataPacket getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }

        private final class FuelTank implements IFluidHandler {
            @Override
            public int getTanks() {
                return 1;
            }

            @Override
            public FluidStack getFluidInTank(int tank) {
                return tank == 0 ? storedFuel() : FluidStack.EMPTY;
            }

            @Override
            public int getTankCapacity(int tank) {
                return tank == 0 ? ThrusterHarnessItem.CAPACITY : 0;
            }

            @Override
            public boolean isFluidValid(int tank, FluidStack fluid) {
                return tank == 0 && ThrusterFuel.accepts(fluid);
            }

            @Override
            public int fill(FluidStack resource, FluidAction action) {
                if (isRemoved() || !isFluidValid(0, resource)) {
                    return 0;
                }
                FluidStack stored = storedFuel();
                if (!stored.isEmpty() && !FluidStack.isSameFluidSameComponents(stored, resource)) {
                    return 0;
                }
                int accepted = Math.min(resource.getAmount(), Math.max(0, getTankCapacity(0) - stored.getAmount()));
                if (accepted > 0 && action.execute()) {
                    storeFuel(resource.copyWithAmount(stored.getAmount() + accepted));
                }
                return accepted;
            }

            @Override
            public FluidStack drain(FluidStack resource, FluidAction action) {
                FluidStack stored = storedFuel();
                if (resource.isEmpty() || !FluidStack.isSameFluidSameComponents(stored, resource)) {
                    return FluidStack.EMPTY;
                }
                return drain(stored, resource.getAmount(), action);
            }

            @Override
            public FluidStack drain(int amount, FluidAction action) {
                return drain(storedFuel(), amount, action);
            }

            private FluidStack drain(FluidStack stored, int amount, FluidAction action) {
                if (isRemoved() || stored.isEmpty() || amount <= 0) {
                    return FluidStack.EMPTY;
                }
                int drained = Math.min(amount, stored.getAmount());
                if (action.execute()) {
                    storeFuel(stored.copyWithAmount(stored.getAmount() - drained));
                }
                return stored.copyWithAmount(drained);
            }
        }
    }
}
