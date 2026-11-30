package com.speleonautics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.speleonautics.Speleonautics;
import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import dev.ryanhcode.sable.sublevel.system.ticket.PhysicsChunkTicketManager;
import java.util.ArrayDeque;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SubLevelPhysicsSystem.class, remap = false)
public abstract class SableBlockPhysicsMixin {
    @Unique
    private final ArrayDeque<Runnable> speleonautics$deferredUpdates = new ArrayDeque<>();

    @Unique
    private boolean speleonautics$loggedDeferredUpdates;

    @Shadow
    public abstract ServerLevel getLevel();

    @WrapOperation(method = "handleBlockChange",
            at = @At(value = "INVOKE", target = "Ldev/ryanhcode/sable/api/physics/PhysicsPipeline;handleBlockChange(Lnet/minecraft/core/SectionPos;Lnet/minecraft/world/level/chunk/LevelChunkSection;IIILnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;)V"))
    private void speleonautics$deferColliderUpdate(PhysicsPipeline pipeline, SectionPos pos, LevelChunkSection section,
            int x, int y, int z, BlockState oldState, BlockState newState, Operation<Void> original) {
        var updates = speleonautics$activeUpdates();
        if (updates == null) {
            original.call(pipeline, pos, section, x, y, z, oldState, newState);
        } else {
            updates.addLast(() -> original.call(pipeline, pos, section, x, y, z, oldState, newState));
        }
    }

    @WrapOperation(method = "handleBlockChange",
            at = @At(value = "INVOKE", target = "Ldev/ryanhcode/sable/sublevel/system/ticket/PhysicsChunkTicketManager;addSectionIfNotTracked(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/LevelChunkSection;Lnet/minecraft/core/SectionPos;Ldev/ryanhcode/sable/api/physics/PhysicsPipeline;)V"))
    private void speleonautics$deferSectionRegistration(PhysicsChunkTicketManager tickets, ServerLevel level,
            LevelChunkSection section, SectionPos pos, PhysicsPipeline pipeline, Operation<Void> original) {
        var updates = speleonautics$activeUpdates();
        if (updates == null) {
            original.call(tickets, level, section, pos, pipeline);
        } else {
            updates.addLast(() -> original.call(tickets, level, section, pos, pipeline));
        }
    }

    @Unique
    private static @Nullable ArrayDeque<Runnable> speleonautics$activeUpdates() {
        SubLevelPhysicsSystem stepping = SubLevelPhysicsSystem.currentlySteppingSystem;
        if (!SubLevelPhysicsSystem.IN_PHYSICS_STEP || stepping == null || !stepping.getLevel().getServer().isSameThread()) {
            return null;
        }
        // A callback can edit a different level, so the running step owns the queue.
        return ((SableBlockPhysicsMixin) (Object) stepping).speleonautics$deferredUpdates;
    }

    @Inject(method = "tickPipelinePhysics",
            at = @At(value = "INVOKE", target = "Ldev/ryanhcode/sable/api/sublevel/ServerSubLevelContainer;processSubLevelRemovals()V"))
    private void speleonautics$applyDeferredUpdates(ServerSubLevelContainer container, CallbackInfo ci) {
        // The native step has returned and Sable has cleared IN_PHYSICS_STEP.
        int count = this.speleonautics$deferredUpdates.size();
        Runnable update;
        while ((update = this.speleonautics$deferredUpdates.pollFirst()) != null) {
            update.run();
        }
        if (count > 0 && !this.speleonautics$loggedDeferredUpdates) {
            this.speleonautics$loggedDeferredUpdates = true;
            Speleonautics.LOGGER.info("[Sable physics] Applied {} deferred block physics updates after a substep in {}",
                    count, getLevel().dimension().location());
        }
    }
}
