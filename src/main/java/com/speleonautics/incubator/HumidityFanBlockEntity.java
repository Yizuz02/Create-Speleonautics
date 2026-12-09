package com.speleonautics.incubator;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import java.util.List;
import net.createmod.catnip.animation.LerpedFloat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

public final class HumidityFanBlockEntity extends KineticBlockEntity {
    private final FluidTank water = new FluidTank(1000, stack -> stack.getFluid() == Fluids.WATER) {
        @Override
        protected void onContentsChanged() {
            if (level != null) level.blockEntityChanged(worldPosition);
        }
    };
    private float angle;
    private float step;
    private LerpedFloat waterLevel;

    HumidityFanBlockEntity(BlockPos pos, BlockState state) {
        super(IncubatorContent.FAN_ENTITY.get(), pos, state);
    }

    FluidTank tank() {
        if (level != null && !level.isClientSide) {
            water.setCapacity(Math.max(water.getFluidAmount(), IncubatorConfig.TANK_CAPACITY.get()));
        }
        return water;
    }

    int availableWater() {
        return water.getFluidAmount();
    }

    int consumeWater(int amount) {
        return water.drain(amount, FluidAction.EXECUTE).getAmount();
    }

    @Override
    public void tick() {
        super.tick();
        if (level.isClientSide || isVirtual()) {
            step = Mth.clamp(getSpeed(), -128, 128) * 0.3F;
            angle = (angle + step) % 360;
            if (waterLevel != null) waterLevel.tickChaser();
        }
    }

    public float angle(float partialTick) {
        return angle + step * partialTick;
    }

    public float waterLevel(float partialTick) {
        return waterLevel == null ? 0 : waterLevel.getValue(partialTick);
    }

    public void showWaterInPonder() {
        if (!isVirtual()) return;
        if (waterLevel == null) waterLevel = LerpedFloat.linear();
        waterLevel.chaseTimed(1, 10);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.put("Water", water.writeToNBT(registries, new CompoundTag()));
        tag.putInt("Capacity", water.getCapacity());
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        water.readFromNBT(registries, tag.getCompound("Water"));
        if (clientPacket) {
            water.setCapacity(Math.max(1, tag.getInt("Capacity")));
            float fill = Mth.clamp((float) water.getFluidAmount() / water.getCapacity(), 0, 1);
            if (waterLevel == null) waterLevel = LerpedFloat.linear().startWithValue(fill);
            else if (waterLevel.getChaseTarget() != fill) waterLevel.chaseTimed(fill, 10);
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        super.addToGoggleTooltip(tooltip, sneaking);
        return containedFluidTooltip(tooltip, sneaking, water);
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (level != null && !level.isClientSide && isChanged()) sendData();
    }

    private boolean isChanged() {
        int amount = water.getFluidAmount();
        int capacity = tank().getCapacity();
        boolean changed = amount != lastSentWater || capacity != lastSentCapacity;
        lastSentWater = amount;
        lastSentCapacity = capacity;
        return changed;
    }

    private int lastSentWater = -1;
    private int lastSentCapacity = -1;
}
