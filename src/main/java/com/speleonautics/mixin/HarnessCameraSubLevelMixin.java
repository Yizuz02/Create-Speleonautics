package com.speleonautics.mixin;

import com.speleonautics.compat.harness.HarnessContraptionCamera;
import dev.ryanhcode.sable.ActiveSableCompanion;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.Position;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ActiveSableCompanion.class, remap = false)
public abstract class HarnessCameraSubLevelMixin {
    @Inject(method = "getVehicleSubLevel(Lnet/minecraft/world/entity/Entity;)Ldev/ryanhcode/sable/sublevel/SubLevel;",
            at = @At("RETURN"), cancellable = true)
    private void speleonautics$findDeckForPerspective(Entity entity, CallbackInfoReturnable<SubLevel> callback) {
        ClientSubLevel deck = HarnessContraptionCamera.deckForPerspectiveCycle(entity);
        if (deck != null) {
            callback.setReturnValue(deck);
        }
    }

    @Inject(method = "getContaining(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/Position;)Ldev/ryanhcode/sable/sublevel/SubLevel;",
            at = @At("RETURN"), cancellable = true)
    private void speleonautics$findDeckForCamera(Level level, Position pos, CallbackInfoReturnable<SubLevel> callback) {
        ClientSubLevel deck = HarnessContraptionCamera.deckForCameraSetup(level, pos);
        if (deck != null) {
            callback.setReturnValue(deck);
        }
    }
}
