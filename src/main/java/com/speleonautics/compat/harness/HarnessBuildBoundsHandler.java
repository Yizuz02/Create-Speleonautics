package com.speleonautics.compat.harness;

import com.speleonautics.Speleonautics;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

@EventBusSubscriber(modid = Speleonautics.MOD_ID)
public final class HarnessBuildBoundsHandler {
    private HarnessBuildBoundsHandler() {
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)
                || !HarnessSubLevelManager.exceedsCap(level, event.getPos(), event.getPlacedBlock())) {
            return;
        }
        event.setCanceled(true);
        if (event.getEntity() instanceof net.minecraft.world.entity.player.Player player) {
            player.displayClientMessage(Component.translatable("speleonautics.harness.build_limit")
                    .withStyle(ChatFormatting.RED), true);
        }
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)
                || !HarnessSubLevelManager.isPermanentPanel(level, event.getPos())) {
            return;
        }
        event.setCanceled(true);
        event.getPlayer().displayClientMessage(Component.translatable("speleonautics.harness.panel_protected")
                .withStyle(ChatFormatting.RED), true);
    }
}
