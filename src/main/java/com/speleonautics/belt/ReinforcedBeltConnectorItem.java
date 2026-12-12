package com.speleonautics.belt;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem;
import com.simibubi.create.foundation.advancement.AllAdvancements;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

public final class ReinforcedBeltConnectorItem extends Item {
    public ReinforcedBeltConnectorItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        ItemStack stack = context.getItemInHand();
        if (player.isShiftKeyDown()) {
            stack.remove(AllDataComponents.BELT_FIRST_SHAFT);
            return InteractionResult.SUCCESS;
        }

        Level level = context.getLevel();
        BlockPos last = context.getClickedPos();
        if (!BeltConnectorItem.validateAxis(level, last)) {
            return InteractionResult.FAIL;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        BlockPos first = stack.get(AllDataComponents.BELT_FIRST_SHAFT);
        if (first == null || (level.isLoaded(first) && !BeltConnectorItem.validateAxis(level, first))) {
            stack.set(AllDataComponents.BELT_FIRST_SHAFT, last);
            player.getCooldowns().addCooldown(this, 5);
            return InteractionResult.CONSUME;
        }
        if (first.equals(last)) {
            stack.remove(AllDataComponents.BELT_FIRST_SHAFT);
            return InteractionResult.CONSUME;
        }

        String issue = ReinforcedBelts.connectionIssue(level, first, last);
        if (issue != null) {
            ReinforcedBelts.feedback(player, issue, ReinforcedBeltConfig.maxLength());
            return InteractionResult.FAIL;
        }
        BlockPos step = ReinforcedBelts.stepBetween(first, last);
        int length = ReinforcedBelts.segmentCount(first, last);
        for (int i = 0; i < length; i++) {
            BlockPos pos = ReinforcedBelts.offset(first, step, i);
            if (!level.mayInteract(player, pos) || !player.mayUseItemAt(pos, context.getClickedFace(), stack)) {
                return InteractionResult.FAIL;
            }
        }

        ReinforcedBelts.withReinforcedRoute(level, first, last, () -> BeltConnectorItem.createBelts(level, first, last));
        stack.remove(AllDataComponents.BELT_FIRST_SHAFT);
        AllAdvancements.BELT.awardTo(player);
        if (!player.isCreative()) {
            stack.shrink(1);
        }
        player.getCooldowns().addCooldown(this, 5);
        return InteractionResult.CONSUME;
    }
}
