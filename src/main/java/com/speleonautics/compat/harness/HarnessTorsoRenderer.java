package com.speleonautics.compat.harness;

import com.speleonautics.Speleonautics;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import java.lang.reflect.Field;
import java.util.Optional;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public final class HarnessTorsoRenderer {
    private static final ClassValue<Optional<BodyParts>> BODIES = new ClassValue<>() {
        @Override
        protected Optional<BodyParts> computeValue(Class<?> type) {
            try {
                var body = type.getDeclaredField("body");
                body.setAccessible(true);
                var part = body.getType();
                return Optional.of(new BodyParts(body, part.getField("rotationPointX"), part.getField("rotationPointY"),
                        part.getField("rotationPointZ"), part.getField("rotateAngleX"), part.getField("rotateAngleY"),
                        part.getField("rotateAngleZ")));
            } catch (ReflectiveOperationException | LinkageError exception) {
                Speleonautics.LOGGER.warn("[Harness] Could not align the animated Tremorsaurus torso", exception);
                return Optional.empty();
            }
        }
    };

    private HarnessTorsoRenderer() {
    }

    public static Vec3 renderFeet(Entity entity, float partialTick) {
        return new Vec3(Mth.lerp(partialTick, entity.xOld, entity.getX()),
                Mth.lerp(partialTick, entity.yOld, entity.getY()), Mth.lerp(partialTick, entity.zOld, entity.getZ()));
    }

    public static void afterSetup(EntityModel<?> model, Entity entity, float partialTick) {
        if (!(entity instanceof LivingEntity dinosaur) || !dinosaur.isAlive()
                || !HarnessEquipHandler.isTremorsaurus(dinosaur) || !HarnessEquipHandler.isEquipped(dinosaur)
                || dinosaur.isPassenger() || LivingEntityRenderer.isEntityUpsideDown(dinosaur)
                || !(HarnessSubLevelManager.carriedSubLevel(dinosaur) instanceof ClientSubLevel deck)) {
            return;
        }
        var body = BODIES.get(model.getClass()).orElse(null);
        if (body == null) {
            return;
        }

        // Reconstruct the torso from the same interpolated pose Sable renders and picks against.
        float yaw = Mth.rotLerp(partialTick, dinosaur.yBodyRotO, dinosaur.yBodyRot);
        var mount = HarnessDeckPose.from(deck, deck.renderPose(partialTick));
        float sit = HarnessSeatedCollision.sample(dinosaur).at(partialTick).sit();
        var torso = HarnessTorsoPose.fromDeck(mount, renderFeet(dinosaur, partialTick), yaw, dinosaur.getScale(), sit);
        try {
            Object part = body.body.get(model);
            body.x.setFloat(part, torso.x());
            body.y.setFloat(part, torso.y());
            body.z.setFloat(part, torso.z());
            body.pitch.setFloat(part, torso.pitch());
            body.sway.setFloat(part, torso.sway());
            body.roll.setFloat(part, torso.roll());
        } catch (IllegalAccessException exception) {
            Speleonautics.LOGGER.error("[Harness] Could not update the animated Tremorsaurus torso", exception);
        }
    }

    private record BodyParts(Field body, Field x, Field y, Field z, Field pitch, Field sway, Field roll) {
    }
}
