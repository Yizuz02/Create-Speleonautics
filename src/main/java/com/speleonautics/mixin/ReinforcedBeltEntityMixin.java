package com.speleonautics.mixin;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.foundation.utility.CreateLang;
import com.speleonautics.belt.ReinforcedBeltConfig;
import com.speleonautics.belt.ReinforcedBelts;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = BeltBlockEntity.class, remap = false)
abstract class ReinforcedBeltEntityMixin extends KineticBlockEntity {
    protected ReinforcedBeltEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Inject(method = "createRenderBoundingBox", at = @At("HEAD"), cancellable = true)
    private void speleonautics$boundLongBelt(CallbackInfoReturnable<AABB> callback) {
        BeltBlockEntity belt = (BeltBlockEntity) (Object) this;
        if (ReinforcedBelts.isReinforced(getBlockState()) && belt.isController() && belt.beltLength >= 2) {
            callback.setReturnValue(AABB.encapsulatingFullBlocks(getBlockPos(), ReinforcedBelts.endOf(belt)).inflate(1));
        }
    }

    @Inject(method = "applyColor", at = @At("HEAD"), cancellable = true)
    private void speleonautics$waitForDyeRoute(DyeColor color, CallbackInfoReturnable<Boolean> callback) {
        if (!isVirtual() && ReinforcedBelts.isReinforced(getBlockState())
                && ReinforcedBelts.editIssue(getLevel(), getBlockPos()) != null) {
            callback.setReturnValue(false);
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        boolean shown = super.addToGoggleTooltip(tooltip, sneaking);
        if (!ReinforcedBelts.isReinforced(getBlockState())) {
            return shown;
        }
        BeltBlockEntity belt = (BeltBlockEntity) (Object) this;
        CreateLang.builder().add(Component.translatable("speleonautics.belt.goggles.length", belt.beltLength,
                ReinforcedBeltConfig.maxLength())).style(ChatFormatting.GOLD).forGoggles(tooltip);
        return true;
    }
}
