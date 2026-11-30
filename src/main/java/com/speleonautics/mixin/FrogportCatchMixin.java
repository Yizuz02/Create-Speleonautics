package com.speleonautics.mixin;

import com.simibubi.create.content.logistics.packagePort.frogport.FrogportBlockEntity;
import com.speleonautics.compat.subterranodon.FrogportCatchAnimation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FrogportBlockEntity.class, remap = false)
public abstract class FrogportCatchMixin implements FrogportCatchAnimation.Access {
    @Unique
    private static final String SPELEONAUTICS_CATCH = "speleonautics:package_catch";
    @Unique
    private @Nullable FrogportCatchAnimation speleonautics$catch;

    @Override
    public @Nullable FrogportCatchAnimation speleonautics$getCatch() {
        Level level = ((FrogportBlockEntity) (Object) this).getLevel();
        return this.speleonautics$catch != null && level != null && this.speleonautics$catch.active(level)
                ? this.speleonautics$catch : null;
    }

    @Override
    public void speleonautics$setCatch(@Nullable FrogportCatchAnimation animation) {
        this.speleonautics$catch = animation;
    }

    @Inject(method = "write", at = @At("RETURN"))
    private void speleonautics$writeCatch(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        FrogportCatchAnimation animation = speleonautics$getCatch();
        if (clientPacket && animation != null) {
            CompoundTag visual = new CompoundTag();
            visual.putLong("started_at", animation.startedAt());
            visual.put("box", animation.box().saveOptional(registries));
            visual.putDouble("x", animation.catchPoint().x);
            visual.putDouble("y", animation.catchPoint().y);
            visual.putDouble("z", animation.catchPoint().z);
            tag.put(SPELEONAUTICS_CATCH, visual);
        }
    }

    @Inject(method = "read", at = @At("RETURN"))
    private void speleonautics$readCatch(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        if (clientPacket) {
            this.speleonautics$catch = null;
            if (tag.contains(SPELEONAUTICS_CATCH, Tag.TAG_COMPOUND)) {
                CompoundTag visual = tag.getCompound(SPELEONAUTICS_CATCH);
                this.speleonautics$catch = new FrogportCatchAnimation(visual.getLong("started_at"),
                        ItemStack.parseOptional(registries, visual.getCompound("box")),
                        new Vec3(visual.getDouble("x"), visual.getDouble("y"), visual.getDouble("z")));
            }
        }
    }

    @Inject(method = "getRenderBoundingBox", at = @At("RETURN"), cancellable = true)
    private void speleonautics$includeCatchPoint(CallbackInfoReturnable<AABB> cir) {
        FrogportCatchAnimation animation = speleonautics$getCatch();
        if (animation != null) {
            cir.setReturnValue(cir.getReturnValue().minmax(new AABB(BlockPos.containing(animation.catchPoint()))));
        }
    }
}
