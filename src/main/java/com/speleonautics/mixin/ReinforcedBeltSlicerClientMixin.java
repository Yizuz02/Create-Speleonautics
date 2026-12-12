package com.speleonautics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.belt.BeltSlicer;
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
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BeltSlicer.class, remap = false)
abstract class ReinforcedBeltSlicerClientMixin {
    @WrapOperation(method = "tickHoveringInformation", at = @At(value = "INVOKE",
            target = "Lcom/tterrag/registrate/util/entry/ItemEntry;isIn(Lnet/minecraft/world/item/ItemStack;)Z"))
    private static boolean speleonautics$recognizeHoverConnector(ItemEntry<?> entry, ItemStack stack, Operation<Boolean> original) {
        return (entry == AllItems.BELT_CONNECTOR && ReinforcedBelts.isReinforcedConnector(stack)) || original.call(entry, stack);
    }

    @WrapOperation(method = "tickHoveringInformation", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/kinetics/belt/BeltSlicer;useConnector(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;Lcom/simibubi/create/content/kinetics/belt/BeltSlicer$Feedback;)Lnet/minecraft/world/ItemInteractionResult;"))
    private static ItemInteractionResult speleonautics$hoverWithActualHand(BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit, BeltSlicer.Feedback feedback,
            Operation<ItemInteractionResult> original) {
        return original.call(state, level, pos, player,
                ReinforcedBelts.isConnector(player.getMainHandItem()) ? hand : InteractionHand.OFF_HAND, hit, feedback);
    }
}
