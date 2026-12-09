package com.speleonautics.compat.subterranodon;

import com.simibubi.create.foundation.damageTypes.CreateDamageSources;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ModConfigSpec.ConfigValue;

final class ThrusterExhaust {
    // Unanimated body pivot from the Alex's Caves model, in blocks.
    static final Vec3 BODY_PIVOT = new Vec3(0, 19.0 / 16, -1.0 / 16);
    // Negative model Y is up on the animated body.
    static final Vec3 HARNESS_MOUNT = new Vec3(0, -11.0 / 16, -0.30);
    private static final double MODEL_FLOOR = 1.501;
    private static final double RADIUS = 1.25;
    private static final ConfigValue<Boolean> ENABLE_DAMAGE =
            ThrusterFuel.config("COMMON", "enableThrusterEntityDamage");

    private ThrusterExhaust() {
    }

    static int color(String style) {
        return switch (style.toLowerCase(Locale.ROOT)) {
            case "experience", "xp" -> 0xa6ff6b;
            case "water_bubble", "bubble" -> 0x7ad1ff;
            default -> 0;
        };
    }

    static Vec3 modelDirection(ThrusterFlight.Mode mode) {
        double tilt = Math.atan2(mode.lift, 0.95 + mode.forward);
        return new Vec3(0, Math.sin(tilt), Math.cos(tilt));
    }

    static Vec3 modelNozzle(int side) {
        // The baked nozzle centers are (-5, 8, 31.15) and (21, 8, 31.15), in model units.
        return HARNESS_MOUNT.add(side * 13.0 / 16, 0, 23.15 / 16);
    }

    static Vec3 toWorldDirection(LivingEntity bird, Vec3 modelVector) {
        Vec3 back = Vec3.directionFromRotation(0, bird.yBodyRot).reverse();
        Vec3 lateral = new Vec3(-back.z, 0, back.x);
        return lateral.scale(modelVector.x).add(0, -modelVector.y, 0).add(back.scale(modelVector.z));
    }

    static Vec3 toWorldPoint(LivingEntity bird, Vec3 modelPoint) {
        Vec3 offset = modelPoint.add(0, -MODEL_FLOOR, 0).scale(bird.getScale());
        return bird.position().add(toWorldDirection(bird, offset));
    }

    static double range(ThrusterFlight.Mode mode) {
        return Mth.lerp(mode.throttle(), 2, 5.5);
    }

    static Vec3 clip(LivingEntity bird, Vec3 start, Vec3 end) {
        return bird.level().clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, bird))
                .getLocation();
    }

    static void affectEntities(ServerLevel level, LivingEntity bird, ThrusterFlight.Mode mode, double power,
            double fuelUseRatio) {
        Vec3 modelDirection = modelDirection(mode);
        Vec3 direction = toWorldDirection(bird, modelDirection);
        double range = range(mode);
        boolean canBurn = ThrusterFuel.value(ENABLE_DAMAGE, true);
        float damage = (float) Mth.clamp(2 * Mth.clamp(fuelUseRatio, 0.25, 32), 0.5, 80);
        Set<Entity> affected = new HashSet<>();
        for (int side = -1; side <= 1; side += 2) {
            Vec3 origin = toWorldPoint(bird, BODY_PIVOT.add(modelNozzle(side)));
            Vec3 end = clip(bird, origin, origin.add(direction.scale(range)));
            double reach = origin.distanceTo(end);
            for (Entity target : level.getEntities(bird, new AABB(origin, end).inflate(RADIUS), entity ->
                    entity.isAlive() && !entity.isSpectator() && !bird.hasIndirectPassenger(entity)
                            && !(entity instanceof Player player && player.isCreative() && player.getAbilities().flying))) {
                if (affected.contains(target)) {
                    continue;
                }
                Vec3 center = target.getBoundingBox().getCenter();
                Vec3 offset = center.subtract(origin);
                double along = offset.dot(direction);
                double radius = RADIUS + target.getBbWidth() * 0.5;
                if (along < 0 || along > reach || offset.subtract(direction.scale(along)).lengthSqr() > radius * radius
                        || level.clip(new ClipContext(origin, center, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, bird))
                                .getType() != HitResult.Type.MISS) {
                    continue;
                }
                affected.add(target);
                push(target, direction, reach, offset.length(), mode.throttle() * power);
                if (canBurn && target instanceof LivingEntity living) {
                    living.igniteForSeconds(4);
                    living.hurt(CreateDamageSources.fanFire(level), damage);
                }
            }
        }
    }

    private static void push(Entity target, Vec3 direction, double reach, double distance, double power) {
        double divisor = target.isShiftKeyDown() ? 4096 : 512;
        double speed = 256 * power / divisor * (reach / Math.max(0.25, distance));
        Vec3 correction = direction.scale(speed).subtract(target.getDeltaMovement());
        target.push(Mth.clamp(correction.x, -5, 5) * 0.125, Mth.clamp(correction.y, -5, 5) * 0.125,
                Mth.clamp(correction.z, -5, 5) * 0.125);
        target.resetFallDistance();
        if (target instanceof Player) {
            target.hurtMarked = true;
        }
    }
}
