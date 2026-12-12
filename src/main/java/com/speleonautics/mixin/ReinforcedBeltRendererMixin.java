package com.speleonautics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import com.speleonautics.belt.ReinforcedBelts;
import com.speleonautics.belt.client.ReinforcedBeltSprites;
import java.util.Optional;
import net.createmod.catnip.render.SpriteShiftEntry;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BeltRenderer.class, remap = false)
abstract class ReinforcedBeltRendererMixin extends SafeBlockEntityRenderer<BeltBlockEntity> {
    @Override
    public boolean shouldRender(BeltBlockEntity belt, Vec3 cameraPos) {
        if (!belt.isController() || belt.beltLength < 2 || !ReinforcedBelts.isReinforced(belt.getBlockState())) {
            return super.shouldRender(belt, cameraPos);
        }
        double distance = getViewDistance();
        return ReinforcedBelts.distanceToSpanSquared(belt.getBlockPos(), ReinforcedBelts.endOf(belt), cameraPos)
                < distance * distance;
    }

    @WrapOperation(method = "renderSafe(Lcom/simibubi/create/content/kinetics/belt/BeltBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V",
            at = @At(value = "INVOKE",
                    target = "Lcom/simibubi/create/content/kinetics/belt/BeltRenderer;getSpriteShiftEntry(Lnet/minecraft/world/item/DyeColor;ZZ)Lnet/createmod/catnip/render/SpriteShiftEntry;"))
    private SpriteShiftEntry speleonautics$reinforcedSurface(DyeColor color, boolean diagonal, boolean bottom,
            Operation<SpriteShiftEntry> original, @Local(argsOnly = true) BeltBlockEntity belt) {
        return color == null && ReinforcedBelts.isReinforced(belt.getBlockState())
                ? ReinforcedBeltSprites.get(diagonal, bottom) : original.call(color, diagonal, bottom);
    }

    @WrapOperation(method = "renderSafe(Lcom/simibubi/create/content/kinetics/belt/BeltBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V",
            at = @At(value = "INVOKE", target = "Ljava/util/Optional;isPresent()Z"))
    private boolean speleonautics$showRubberWhenStopped(Optional<DyeColor> dye, Operation<Boolean> original,
            @Local(argsOnly = true) BeltBlockEntity belt) {
        return ReinforcedBelts.isReinforced(belt.getBlockState()) || original.call(dye);
    }
}
