package com.speleonautics.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.speleonautics.belt.ReinforcedBeltConfig;
import com.speleonautics.belt.ReinforcedBelts;
import com.tterrag.registrate.util.entry.ItemEntry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.storage.loot.LootParams;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = BeltBlock.class, remap = false)
abstract class ReinforcedBeltBlockMixin {
    @Inject(method = "createBlockStateDefinition", at = @At("TAIL"))
    private void speleonautics$addTier(StateDefinition.Builder<Block, BlockState> builder, CallbackInfo callback) {
        builder.add(ReinforcedBelts.REINFORCED);
    }

    @WrapOperation(method = "<init>", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/kinetics/belt/BeltBlock;registerDefaultState(Lnet/minecraft/world/level/block/state/BlockState;)V"))
    private void speleonautics$defaultTier(BeltBlock belt, BlockState state, Operation<Void> original) {
        original.call(belt, state.setValue(ReinforcedBelts.REINFORCED, false));
    }

    @WrapOperation(method = "useItemOn", at = @At(value = "INVOKE",
            target = "Lcom/tterrag/registrate/util/entry/ItemEntry;isIn(Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean speleonautics$recognizeConnector(ItemEntry<?> entry, ItemStack stack, Operation<Boolean> original) {
        return (entry == AllItems.BELT_CONNECTOR && ReinforcedBelts.isReinforcedConnector(stack)) || original.call(entry, stack);
    }

    @WrapOperation(method = {"getCloneItemStack", "getRequiredItems"}, at = @At(value = "INVOKE",
            target = "Lcom/tterrag/registrate/util/entry/ItemEntry;asStack()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack speleonautics$matchingConnector(ItemEntry<?> entry, Operation<ItemStack> original,
            @Local(argsOnly = true) BlockState state) {
        return ReinforcedBelts.isReinforced(state) ? ReinforcedBelts.connector() : original.call(entry);
    }

    @Inject(method = "getDrops", at = @At("RETURN"), cancellable = true)
    private void speleonautics$reinforcedDrops(BlockState state, LootParams.Builder params,
            CallbackInfoReturnable<List<ItemStack>> callback) {
        if (ReinforcedBelts.isReinforced(state)) {
            var drops = new ArrayList<>(callback.getReturnValue());
            drops.replaceAll(stack -> AllItems.BELT_CONNECTOR.isIn(stack)
                    ? stack.transmuteCopy(ReinforcedBelts.connector().getItem(), stack.getCount()) : stack);
            callback.setReturnValue(drops);
        }
    }

    @WrapMethod(method = "onRemove")
    private void speleonautics$dismantleIteratively(BlockState state, Level level, BlockPos pos, BlockState replacement,
            boolean moving, Operation<Void> original) {
        if (!level.isClientSide && !moving && !state.is(replacement.getBlock()) && ReinforcedBelts.isReinforced(state)) {
            original.call(state, level, pos, replacement, true);
            ReinforcedBelts.dismantle(level, pos, state);
        } else {
            original.call(state, level, pos, replacement, moving);
        }
    }

    @Inject(method = "initBelt", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/kinetics/belt/BeltBlock;getBeltChain(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;)Ljava/util/List;"),
            cancellable = true)
    private static void speleonautics$waitForCompleteRoute(Level level, BlockPos segment, CallbackInfo callback,
            @Local(ordinal = 1) BlockPos start) {
        if (!ReinforcedBelts.isReinforced(level.getBlockState(start))) {
            return;
        }
        BlockPos pos = start;
        for (int i = 0; i < ReinforcedBeltConfig.MAX_LENGTH && pos != null; i++) {
            if (!level.isLoaded(pos)) {
                callback.cancel();
                return;
            }
            BlockState state = level.getBlockState(pos);
            if (!ReinforcedBelts.isReinforced(state)) {
                if (state.getBlock() instanceof BeltBlock) {
                    callback.cancel();
                }
                return;
            }
            pos = BeltBlock.nextSegmentPosition(state, pos, true);
        }
        if (pos != null) {
            callback.cancel();
        }
    }
}
