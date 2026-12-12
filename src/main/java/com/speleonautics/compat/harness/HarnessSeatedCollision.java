package com.speleonautics.compat.harness;

import com.speleonautics.entities.ModAttachments;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.EntityEvent;

public final class HarnessSeatedCollision {
    private static final double CONTACT = 1.0e-5;
    private static final ThreadLocal<Entity> REFRESHING = new ThreadLocal<>();

    private HarnessSeatedCollision() {
    }

    public static HarnessTorsoPose.Sample sample(Entity dinosaur) {
        return dinosaur.hasData(ModAttachments.HARNESS_TORSO_POSE)
                ? dinosaur.getData(ModAttachments.HARNESS_TORSO_POSE) : HarnessTorsoPose.Sample.DEFAULT;
    }

    public static boolean hasPose(Entity dinosaur) {
        return dinosaur.hasData(ModAttachments.HARNESS_TORSO_POSE);
    }

    static void sync(LivingEntity dinosaur, HarnessTorsoPose oldPose, HarnessTorsoPose newPose) {
        var sample = new HarnessTorsoPose.Sample(oldPose, newPose);
        if (!dinosaur.hasData(ModAttachments.HARNESS_TORSO_POSE) || !sample.equals(sample(dinosaur))) {
            dinosaur.setData(ModAttachments.HARNESS_TORSO_POSE, sample);
        }
        refresh(dinosaur);
    }

    static void onSize(EntityEvent.Size event) {
        if (event.getEntity() instanceof LivingEntity dinosaur && HarnessEquipHandler.isTremorsaurus(dinosaur)
                && dinosaur.isAddedToLevel() && hasPose(dinosaur)) {
            event.setNewSize(dimensions(event.getNewSize(), dinosaur.getScale(), sample(dinosaur).current().sit()));
        }
    }

    static void refresh(LivingEntity dinosaur) {
        float sit = sample(dinosaur).current().sit();
        var target = dimensions(dinosaur.getDimensions(dinosaur.getPose()), dinosaur.getScale(), sit);
        if (Math.abs(dinosaur.getBbHeight() - target.height()) < CONTACT) {
            return;
        }
        // Clearance was checked before accepting the larger size. Keep the same feet position.
        REFRESHING.set(dinosaur);
        try {
            dinosaur.refreshDimensions();
        } finally {
            REFRESHING.remove();
        }
    }

    public static boolean isControlledRefresh(Entity entity) {
        return REFRESHING.get() == entity;
    }

    static void finishUnequipping(LivingEntity dinosaur) {
        if (!hasPose(dinosaur)) {
            return;
        }
        if (sample(dinosaur).current().sit() > 0
                && (dinosaur instanceof net.minecraft.world.entity.TamableAnimal animal && animal.isInSittingPose()
                        || !hasExpansionRoom(dinosaur, 0, null, null))) {
            return;
        }
        dinosaur.removeData(ModAttachments.HARNESS_TORSO_POSE);
        refresh(dinosaur);
    }

    static boolean hasExpansionRoom(LivingEntity dinosaur, float targetSit, HarnessTerrainCollision.Deck cargo,
            HarnessDeckPose deckPose) {
        var standing = dinosaur.getDimensions(dinosaur.getPose());
        float targetHeight = dimensions(standing, dinosaur.getScale(), targetSit).height();
        AABB current = dinosaur.getBoundingBox();
        double top = current.minY + targetHeight;
        if (top <= current.maxY + CONTACT) {
            return true;
        }
        AABB added = new AABB(current.minX + CONTACT, current.maxY, current.minZ + CONTACT,
                current.maxX - CONTACT, top, current.maxZ - CONTACT);
        var level = dinosaur.level();
        return top <= level.getMaxBuildHeight()
                && !level.getBlockCollisions(dinosaur, added).iterator().hasNext()
                && level.getEntityCollisions(dinosaur, added).isEmpty()
                && (cargo == null || !HarnessTerrainCollision.touchesCargo(level, cargo, deckPose, added));
    }

    static EntityDimensions dimensions(EntityDimensions base, float scale, float sit) {
        float drop = HarnessTorsoPose.SIT_DROP * scale * sit;
        float height = Math.max(base.height() - drop, base.height() * 0.5f);
        return new EntityDimensions(base.width(), height, Math.max(0.1f, Math.min(height, base.eyeHeight() - drop)),
                base.attachments(), base.fixed());
    }
}
