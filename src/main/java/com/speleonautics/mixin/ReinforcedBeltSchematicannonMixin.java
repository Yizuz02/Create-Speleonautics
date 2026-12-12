package com.speleonautics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.schematics.cannon.SchematicannonBlockEntity;
import com.speleonautics.belt.ReinforcedBeltConfig;
import com.speleonautics.belt.ReinforcedBelts;
import com.tterrag.registrate.util.entry.ItemEntry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SchematicannonBlockEntity.class, remap = false)
abstract class ReinforcedBeltSchematicannonMixin {
    @Inject(method = "shouldPlace", at = @At("HEAD"), cancellable = true)
    private void speleonautics$protectExistingBeltTier(BlockPos pos, BlockState schematicState, BlockEntity entity,
            BlockState existingState, BlockState otherState, boolean normalCube, CallbackInfoReturnable<Boolean> callback) {
        if (schematicState.getBlock() instanceof BeltBlock && existingState.getBlock() instanceof BeltBlock
                && ReinforcedBelts.isReinforced(schematicState) != ReinforcedBelts.isReinforced(existingState)) {
            callback.setReturnValue(false);
        }
    }

    @Inject(method = "shouldIgnoreBlockState", at = @At("HEAD"), cancellable = true)
    private void speleonautics$skipOversizedReinforcedBelts(BlockState state, BlockEntity entity,
            CallbackInfoReturnable<Boolean> callback) {
        if (ReinforcedBelts.isReinforced(state) && entity instanceof BeltBlockEntity belt
                && (belt.beltLength < 2 || belt.beltLength > ReinforcedBeltConfig.maxLength())) {
            callback.setReturnValue(true);
        }
    }

    @WrapOperation(method = "launchBelt", at = @At(value = "INVOKE",
            target = "Lcom/tterrag/registrate/util/entry/ItemEntry;asStack()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack speleonautics$launchMatchingConnector(ItemEntry<?> entry, Operation<ItemStack> original,
            @Local(argsOnly = true) BlockState state) {
        return ReinforcedBelts.isReinforced(state) ? ReinforcedBelts.connector() : original.call(entry);
    }
}
