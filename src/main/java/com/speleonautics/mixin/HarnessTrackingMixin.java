package com.speleonautics.mixin;

import com.speleonautics.Speleonautics;
import com.speleonautics.compat.harness.HarnessSubLevelManager;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelTrackingSystem;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SubLevelTrackingSystem.class, remap = false)
public abstract class HarnessTrackingMixin {
    @Inject(method = "sendFullSync", at = @At("TAIL"))
    private void speleonautics$logFullSync(ServerPlayer player, ServerSubLevel subLevel, CustomPacketPayload header,
            CallbackInfo callback) {
        if (HarnessSubLevelManager.isCarried(subLevel)) {
            Speleonautics.LOGGER.info("[Harness] Sent deck {} to client {} in {}",
                    subLevel.getUniqueId(), player.getUUID(), subLevel.getLevel().dimension().location());
        }
    }
}
