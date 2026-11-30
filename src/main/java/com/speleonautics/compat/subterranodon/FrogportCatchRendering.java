package com.speleonautics.compat.subterranodon;

import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.logistics.packagePort.PackagePortBlockEntity;
import com.simibubi.create.content.logistics.packagePort.PackagePortTarget.ChainConveyorFrogportTarget;
import com.simibubi.create.content.logistics.packagePort.frogport.FrogportBlockEntity;
import net.createmod.catnip.animation.LerpedFloat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

public final class FrogportCatchRendering {
    private FrogportCatchRendering() {
    }

    public static void render(FrogportBlockEntity frogport, float partialTick, Runnable draw) {
        if (((FrogportCatchAnimation.Access) frogport).speleonautics$getCatch() == null) {
            draw.run();
            return;
        }
        // Both Create's block renderer and Flywheel visual read the same fields.
        synchronized (frogport) {
            FrogportCatchAnimation animation = ((FrogportCatchAnimation.Access) frogport).speleonautics$getCatch();
            if (animation == null || frogport.isAnimationInProgress()) {
                draw.run();
                return;
            }
            var modelId = BuiltInRegistries.ITEM.getKey(animation.box().getItem());
            if (!AllPartialModels.PACKAGES.containsKey(modelId) || !AllPartialModels.PACKAGE_RIGGING.containsKey(modelId)) {
                draw.run();
                return;
            }

            double elapsed = frogport.getLevel().getGameTime() - animation.startedAt() + partialTick;
            boolean reaching = elapsed < FrogportCatchAnimation.EXTEND_TICKS;
            double extension = Math.clamp(elapsed / FrogportCatchAnimation.EXTEND_TICKS, 0, 1);
            double retract = Math.clamp((elapsed - FrogportCatchAnimation.EXTEND_TICKS)
                    / (FrogportCatchAnimation.DURATION - FrogportCatchAnimation.EXTEND_TICKS), 0, 1);
            // Create's incoming tongue length is (1 - 1.25 * progress)^5.
            double progress = reaching ? 0.8 * (1 - Math.pow(extension, 0.2)) : 0.8 * retract;

            var previousTarget = frogport.target;
            var previousProgress = frogport.animationProgress;
            var previousBox = frogport.animatedPackage;
            boolean previousDeposit = frogport.currentlyDepositing;
            try {
                frogport.target = new AirCatchTarget(animation.catchPoint(), reaching);
                frogport.animationProgress = LerpedFloat.linear().startWithValue(progress)
                        .chase(1, 0.1, LerpedFloat.Chaser.LINEAR);
                frogport.animatedPackage = animation.box();
                frogport.currentlyDepositing = false;
                draw.run();
            } finally {
                frogport.target = previousTarget;
                frogport.animationProgress = previousProgress;
                frogport.animatedPackage = previousBox;
                frogport.currentlyDepositing = previousDeposit;
            }
        }
    }

    public static void holdBoxUntilCaught(FrogportBlockEntity frogport, Args args, int offsetIndex) {
        if (frogport.target instanceof AirCatchTarget target && target.reaching) {
            Vec3 offset = args.get(offsetIndex);
            args.set(offsetIndex + 1, 0.5F);
            args.set(offsetIndex + 2, (float) offset.length());
        }
    }

    // Used only during rendering. Neither the server nor Create's routing sees a different link.
    private static final class AirCatchTarget extends ChainConveyorFrogportTarget {
        private final Vec3 point;
        private final boolean reaching;

        private AirCatchTarget(Vec3 point, boolean reaching) {
            super(BlockPos.ZERO, 0, BlockPos.ZERO, false);
            this.point = point;
            this.reaching = reaching;
        }

        @Override
        public Vec3 getExactTargetLocation(PackagePortBlockEntity port, LevelAccessor level, BlockPos pos) {
            // Account for the incoming tongue offset and Create's package model offset.
            return this.point.add(0, 0.5625, 0);
        }
    }
}
