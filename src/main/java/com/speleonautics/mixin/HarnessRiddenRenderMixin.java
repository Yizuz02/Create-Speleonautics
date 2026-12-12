package com.speleonautics.mixin;

import com.speleonautics.compat.harness.HarnessEquipHandler;
import com.speleonautics.compat.harness.HarnessSeatedCollision;
import com.speleonautics.compat.harness.HarnessSubLevelManager;
import com.speleonautics.compat.harness.HarnessTorsoRenderer;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ClientSubLevel.class, remap = false)
public abstract class HarnessRiddenRenderMixin {
    @Inject(method = "renderPose(F)Ldev/ryanhcode/sable/companion/math/Pose3dc;", at = @At("RETURN"))
    private void speleonautics$renderLocalRiddenDeck(float partialTick, CallbackInfoReturnable<Pose3dc> callback) {
        var player = Minecraft.getInstance().player;
        if (player != null && player.getVehicle() instanceof LivingEntity dinosaur
                && dinosaur.getControllingPassenger() == player && HarnessEquipHandler.isTremorsaurus(dinosaur)) {
            ClientSubLevel subLevel = (ClientSubLevel) (Object) this;
            if (HarnessSubLevelManager.carriedSubLevel(dinosaur) == subLevel
                    && callback.getReturnValue() instanceof Pose3d renderPose) {
                // Sable caches this pose for its renderer and client-side picking.
                float yaw = Mth.rotLerp(partialTick, dinosaur.yRotO, dinosaur.getYRot());
                if (HarnessSeatedCollision.hasPose(dinosaur)) {
                    var mount = HarnessSeatedCollision.sample(dinosaur).at(partialTick)
                            .deck(HarnessTorsoRenderer.renderFeet(dinosaur, partialTick), yaw, dinosaur.getScale());
                    HarnessSubLevelManager.alignPose(renderPose, subLevel, mount);
                }
            }
        }
    }
}
