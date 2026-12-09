package com.speleonautics.items;

import com.simibubi.create.foundation.utility.CreateLang;
import com.speleonautics.Speleonautics;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ThrusterHarnessItem extends BlockItem {
    public static final int CAPACITY = 8_000;
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Speleonautics.MOD_ID);
    // SimpleFluidContent wraps the same persistent and network formats as the original FluidStack.
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SimpleFluidContent>> FUEL =
            COMPONENTS.registerComponentType("thruster_fuel",
                    builder -> builder.persistent(SimpleFluidContent.CODEC).networkSynchronized(SimpleFluidContent.STREAM_CODEC));

    public ThrusterHarnessItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return true;
    }

    @Override
    public int getEnchantmentValue(ItemStack stack) {
        return 10;
    }

    public static FluidStack fuel(ItemStack harness) {
        return harness.getOrDefault(FUEL, SimpleFluidContent.EMPTY).copy();
    }

    public static ItemStack withFuel(ItemStack harness, FluidStack tank) {
        ItemStack result = harness.copy();
        if (tank.isEmpty()) {
            result.remove(FUEL);
        } else {
            result.set(FUEL, SimpleFluidContent.copyOf(tank.copyWithAmount(Math.min(CAPACITY, tank.getAmount()))));
        }
        return result;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        FluidStack fluid = fuel(stack);
        if (fluid.isEmpty()) {
            tooltip.add(Component.translatable("item.speleonautics.thruster_harness.empty").withStyle(ChatFormatting.GRAY));
            return;
        }
        tooltip.add(CreateLang.fluidName(fluid).style(ChatFormatting.GRAY).component()
                .append(" ")
                .append(formatAmount(fluid.getAmount(), ChatFormatting.GOLD))
                .append(" / ")
                .append(formatAmount(CAPACITY, ChatFormatting.GRAY)));
    }

    private static Component formatAmount(int amount, ChatFormatting color) {
        return CreateLang.number(amount).style(color).component()
                .append(Component.translatable("create.generic.unit.millibuckets").withStyle(color));
    }
}
