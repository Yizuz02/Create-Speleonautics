package com.speleonautics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.speleonautics.compat.harness.HarnessFollowNavigation;
import dev.ryanhcode.sable.mixinterface.clip_overwrite.ClipContextExtension;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = PathNavigation.class, remap = false)
public abstract class HarnessNavigationClipMixin {
    @WrapOperation(method = "isClearForMovementBetween", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;clip(Lnet/minecraft/world/level/ClipContext;)Lnet/minecraft/world/phys/BlockHitResult;"))
    private static BlockHitResult speleonautics$skipOwnHarness(Level level, ClipContext context,
            Operation<BlockHitResult> original, Mob mob, Vec3 from, Vec3 to, boolean includeFluids) {
        ServerSubLevel deck = mob instanceof TamableAnimal animal ? HarnessFollowNavigation.deck(animal) : null;
        if (deck != null) {
            var sable = (ClipContextExtension) context;
            var previous = sable.sable$getSubLevelIgnoring();
            sable.sable$setSubLevelIgnoring(candidate -> candidate == deck
                    || (previous != null && previous.test(candidate)));
        }
        return original.call(level, context);
    }
}
