package com.speleonautics.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.BeltHelper;
import com.simibubi.create.content.kinetics.belt.BeltSlicer;
import com.speleonautics.belt.ReinforcedBeltConfig;
import com.speleonautics.belt.ReinforcedBelts;
import com.tterrag.registrate.util.entry.ItemEntry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = BeltSlicer.class, remap = false)
abstract class ReinforcedBeltSlicerMixin {
    @Shadow
    static boolean hoveringEnd(BlockState state, BlockHitResult hit) {
        throw new AssertionError();
    }

    @WrapMethod(method = "useConnector")
    private static ItemInteractionResult speleonautics$checkEdit(BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit, BeltSlicer.Feedback feedback,
            Operation<ItemInteractionResult> original) {
        ItemStack connector = player.getItemInHand(hand);
        boolean reinforced = ReinforcedBelts.isReinforced(state);
        if (reinforced != ReinforcedBelts.isReinforcedConnector(connector)) {
            ReinforcedBelts.feedback(player, "mixed_tiers");
            return ItemInteractionResult.FAIL;
        }
        if (!hoveringEnd(state, hit)) {
            return original.call(state, level, pos, player, hand, hit, feedback);
        }
        BlockPos next = ReinforcedBelts.extensionTarget(state, pos);
        if (!reinforced) {
            if (level.isLoaded(next) && ReinforcedBelts.isReinforced(level.getBlockState(next))) {
                ReinforcedBelts.feedback(player, "mixed_tiers");
                return ItemInteractionResult.FAIL;
            }
            return original.call(state, level, pos, player, hand, hit, feedback);
        }

        String issue = ReinforcedBelts.editIssue(level, pos);
        if (issue != null) {
            ReinforcedBelts.feedback(player, issue);
            return ItemInteractionResult.FAIL;
        }
        if (!level.isInWorldBounds(next) || !level.isLoaded(next)) {
            ReinforcedBelts.feedback(player, "chunk_unloaded");
            return ItemInteractionResult.FAIL;
        }
        if (!level.mayInteract(player, next) || !player.mayUseItemAt(next, hit.getDirection(), connector)) {
            return ItemInteractionResult.FAIL;
        }

        BlockState nextState = level.getBlockState(next);
        boolean merge = nextState.getBlock() instanceof BeltBlock;
        int length = BeltHelper.getControllerBE(level, pos).beltLength;
        if (merge) {
            if (!ReinforcedBelts.isReinforced(nextState)) {
                ReinforcedBelts.feedback(player, "mixed_tiers");
                return ItemInteractionResult.FAIL;
            }
            if (!ReinforcedBelts.isEndpoint(nextState) || !ReinforcedBelts.extensionTarget(nextState, next).equals(pos)) {
                return ItemInteractionResult.FAIL;
            }
            issue = ReinforcedBelts.editIssue(level, next);
            if (issue != null) {
                ReinforcedBelts.feedback(player, issue);
                return ItemInteractionResult.FAIL;
            }
            length += BeltHelper.getControllerBE(level, next).beltLength;
        } else {
            length++;
        }
        int limit = ReinforcedBeltConfig.maxLength();
        if (length > limit) {
            ReinforcedBelts.feedback(player, "too_long", limit);
            return ItemInteractionResult.FAIL;
        }

        ItemInteractionResult result = original.call(state, level, pos, player, hand, hit, feedback);
        if (result == ItemInteractionResult.SUCCESS && !level.isClientSide && !player.isCreative()) {
            connector.shrink(1);
        }
        return result;
    }

    @WrapMethod(method = "useWrench")
    private static ItemInteractionResult speleonautics$checkSplit(BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit, BeltSlicer.Feedback feedback,
            Operation<ItemInteractionResult> original) {
        if (ReinforcedBelts.isReinforced(state)) {
            String issue = ReinforcedBelts.editIssue(level, pos);
            if (issue != null) {
                ReinforcedBelts.feedback(player, issue);
                return ItemInteractionResult.FAIL;
            }
        }
        return original.call(state, level, pos, player, hand, hit, feedback);
    }

    @WrapOperation(method = "useConnector", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/kinetics/belt/item/BeltConnectorItem;maxLength()Ljava/lang/Integer;"))
    private static Integer speleonautics$reinforcedEditLimit(Operation<Integer> original, @Local(argsOnly = true) BlockState state) {
        return ReinforcedBelts.isReinforced(state) ? ReinforcedBeltConfig.maxLength() : original.call();
    }

    @WrapOperation(method = "useWrench", at = @At(value = "INVOKE",
            target = "Lcom/tterrag/registrate/util/entry/ItemEntry;isIn(Lnet/minecraft/world/item/ItemStack;)Z"))
    private static boolean speleonautics$splitCost(ItemEntry<?> entry, ItemStack stack, Operation<Boolean> original,
            @Local(argsOnly = true) BlockState state) {
        return ReinforcedBelts.isReinforced(state) ? ReinforcedBelts.isReinforcedConnector(stack) : original.call(entry, stack);
    }

    @WrapOperation(method = {"useWrench", "useConnector"}, at = @At(value = "INVOKE",
            target = "Lcom/tterrag/registrate/util/entry/ItemEntry;asStack()Lnet/minecraft/world/item/ItemStack;"))
    private static ItemStack speleonautics$refundMatchingConnector(ItemEntry<?> entry, Operation<ItemStack> original,
            @Local(argsOnly = true) BlockState state) {
        return ReinforcedBelts.isReinforced(state) ? ReinforcedBelts.connector() : original.call(entry);
    }

    @Inject(method = "beltStatesCompatible", at = @At("HEAD"), cancellable = true)
    private static void speleonautics$neverMergeDifferentTiers(BlockState state, BlockState neighbor,
            CallbackInfoReturnable<Boolean> callback) {
        if (ReinforcedBelts.isReinforced(state) != ReinforcedBelts.isReinforced(neighbor)) {
            callback.setReturnValue(false);
        }
    }
}
