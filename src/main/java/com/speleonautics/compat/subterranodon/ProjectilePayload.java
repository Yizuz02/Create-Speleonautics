package com.speleonautics.compat.subterranodon;

import com.speleonautics.Speleonautics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

enum ProjectilePayload {
    DEPTH_CHARGE("depth_charge", "depth_charge", 24.0),
    GLOW_INK_BOMB("glow_ink_bomb", "ink_bomb", 6.0);

    private final ResourceLocation itemId;
    private final ResourceLocation entityId;
    private final double releaseHeight;

    ProjectilePayload(String itemId, String entityId, double releaseHeight) {
        this.itemId = ResourceLocation.fromNamespaceAndPath("alexscaves", itemId);
        this.entityId = ResourceLocation.fromNamespaceAndPath("alexscaves", entityId);
        this.releaseHeight = releaseHeight;
    }

    static @Nullable ProjectilePayload of(ItemStack stack) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (DEPTH_CHARGE.itemId.equals(id)) {
            return DEPTH_CHARGE;
        }
        return GLOW_INK_BOMB.itemId.equals(id) ? GLOW_INK_BOMB : null;
    }

    double minimumReleaseY(ServerLevel level, Vec3 target) {
        BlockPos mark = BlockPos.containing(target);
        double surface = target.y;
        if (level.hasChunkAt(mark) && level.getFluidState(mark).is(FluidTags.WATER)) {
            surface = Math.max(surface, level.getHeight(Heightmap.Types.MOTION_BLOCKING, mark.getX(), mark.getZ()));
        }
        return surface + this.releaseHeight;
    }

    boolean release(ServerLevel level, Vec3 origin, ItemStack stack, TamableAnimal carrier) {
        if (!(BuiltInRegistries.ENTITY_TYPE.getOptional(this.entityId).map(type -> type.create(level))
                .orElse(null) instanceof ThrowableItemProjectile projectile)) {
            Speleonautics.LOGGER.warn("[Subterranodon] Could not create projectile {} for {}", this.entityId, this.itemId);
            return false;
        }
        if (this == GLOW_INK_BOMB) {
            try {
                projectile.getClass().getMethod("setGlowingBomb", boolean.class).invoke(projectile, true);
            } catch (ReflectiveOperationException exception) {
                Speleonautics.LOGGER.error("[Subterranodon] Could not configure the Glow Ink Bomb projectile", exception);
                return false;
            }
        }

        projectile.setItem(stack);
        // Native projectile owner checks keep the bird clear as the payload leaves the barrel.
        projectile.setOwner(carrier);
        projectile.moveTo(origin.x, origin.y, origin.z);
        projectile.setDeltaMovement(0, -0.25, 0);
        if (!level.addFreshEntity(projectile)) {
            return false;
        }
        DeliveryChunkTickets.holdPayload(level, origin, projectile.getUUID());
        Speleonautics.LOGGER.info("[Subterranodon] {} released {} as projectile {} at {}",
                carrier.getUUID(), this.itemId, projectile.getUUID(), origin);
        return true;
    }
}
