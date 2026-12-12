package com.speleonautics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityVisual;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltVisual;
import com.speleonautics.belt.ReinforcedBelts;
import com.speleonautics.belt.client.ReinforcedBeltSprites;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import net.createmod.catnip.render.SpriteShiftEntry;
import net.minecraft.world.item.DyeColor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BeltVisual.class, remap = false)
abstract class ReinforcedBeltVisualMixin extends KineticBlockEntityVisual<BeltBlockEntity> {
    protected ReinforcedBeltVisualMixin(VisualizationContext context, BeltBlockEntity entity, float partialTick) {
        super(context, entity, partialTick);
    }

    @WrapOperation(method = {"<init>", "update"}, at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/kinetics/belt/BeltRenderer;getSpriteShiftEntry(Lnet/minecraft/world/item/DyeColor;ZZ)Lnet/createmod/catnip/render/SpriteShiftEntry;"))
    private SpriteShiftEntry speleonautics$reinforcedSurface(DyeColor color, boolean diagonal, boolean bottom,
            Operation<SpriteShiftEntry> original) {
        return color == null && ReinforcedBelts.isReinforced(blockEntity.getBlockState())
                ? ReinforcedBeltSprites.get(diagonal, bottom) : original.call(color, diagonal, bottom);
    }
}
