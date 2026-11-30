package com.speleonautics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.speleonautics.compat.harness.HarnessEquipHandler;
import com.speleonautics.compat.harness.HarnessSubLevelManager;
import com.speleonautics.compat.subterranodon.FallingPayload;
import dev.ryanhcode.sable.ActiveSableCompanion;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.entity_collision.SubLevelEntityCollision;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = SubLevelEntityCollision.class, remap = false)
public abstract class HarnessSubLevelCollisionMixin {
    @WrapOperation(
            method = "collide(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;Ldev/ryanhcode/sable/api/math/LevelReusedVectors;)Ldev/ryanhcode/sable/sublevel/entity_collision/SubLevelEntityCollision$CollisionInfo;",
            at = @At(value = "INVOKE", target = "Ldev/ryanhcode/sable/ActiveSableCompanion;getVehicleSubLevel(Lnet/minecraft/world/entity/Entity;)Ldev/ryanhcode/sable/sublevel/SubLevel;", remap = false),
            remap = false)
    private static SubLevel ignoreCarrierCollision(ActiveSableCompanion helper, Entity entity,
            Operation<SubLevel> original, @Local(name = "subLevel") SubLevel candidate) {
        // Sable skips the current candidate when it matches the vehicle sublevel.
        if (FallingPayload.wasReleasedBy(candidate, entity)) {
            return candidate;
        }
        Entity carrier = HarnessEquipHandler.isTremorsaurus(entity) ? entity : entity.getVehicle();
        if (carrier != null && HarnessEquipHandler.isTremorsaurus(carrier)) {
            SubLevel carried = HarnessSubLevelManager.carriedSubLevel(carrier);
            if (carried != null) {
                return carried;
            }
        }
        return original.call(helper, entity);
    }
}
