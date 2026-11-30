package com.speleonautics.compat.harness;

import com.speleonautics.Speleonautics;
import dev.ryanhcode.sable.mixinhelpers.camera.new_camera_types.SableCameraTypes;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Position;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public final class HarnessContraptionCamera {
    private static final ThreadLocal<View> ACTIVE_VIEW = new ThreadLocal<>();

    private HarnessContraptionCamera() {
    }

    public static void beginPerspectiveCycle(Minecraft minecraft) {
        LivingEntity dinosaur = riddenCarrier(minecraft);
        if (dinosaur != null) {
            if (HarnessSubLevelManager.carriedSubLevel(dinosaur) instanceof ClientSubLevel deck) {
                LocalPlayer player = minecraft.player;
                ACTIVE_VIEW.set(new View(player, dinosaur, deck, new RiderAngles(player)));
            } else {
                Speleonautics.LOGGER.warn("[Harness] Contraption camera unavailable for dinosaur {} until its deck loads",
                        dinosaur.getUUID());
            }
        }
    }

    public static void endPerspectiveCycle(Minecraft minecraft) {
        View view = ACTIVE_VIEW.get();
        if (view != null) {
            ACTIVE_VIEW.remove();
            // Sable converts between plot and world look directions. A dinosaur's rider always steers in world space.
            if (view.angles() != null) {
                view.angles().restore(view.player());
            }
            Speleonautics.LOGGER.info("[Harness] Deck {} camera perspective {}", view.deck().getUniqueId(),
                    minecraft.options.getCameraType());
        }
    }

    public static void beginCameraSetup(Minecraft minecraft) {
        CameraType type = minecraft.options.getCameraType();
        if (type == SableCameraTypes.SUB_LEVEL_VIEW || type == SableCameraTypes.SUB_LEVEL_VIEW_UNLOCKED) {
            LivingEntity dinosaur = riddenCarrier(minecraft);
            if (dinosaur != null && HarnessSubLevelManager.carriedSubLevel(dinosaur) instanceof ClientSubLevel deck) {
                ACTIVE_VIEW.set(new View(minecraft.player, dinosaur, deck, null));
            }
        }
    }

    public static void endCameraSetup() {
        ACTIVE_VIEW.remove();
    }

    private static @Nullable LivingEntity riddenCarrier(Minecraft minecraft) {
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.getCameraEntity() != player
                || !(player.getVehicle() instanceof LivingEntity dinosaur)
                || !dinosaur.isAlive() || !HarnessEquipHandler.isTremorsaurus(dinosaur)
                || !HarnessEquipHandler.isEquipped(dinosaur)) {
            return null;
        }
        return dinosaur;
    }

    public static @Nullable ClientSubLevel deckForPerspectiveCycle(Entity entity) {
        View view = ACTIVE_VIEW.get();
        return view != null && view.angles() != null && view.player() == entity ? view.deck() : null;
    }

    public static @Nullable ClientSubLevel deckForCameraSetup(Level level, Position pos) {
        View view = ACTIVE_VIEW.get();
        // Sable queries the exact position of the vehicle when validating and centering the camera.
        return view != null && view.angles() == null && view.dinosaur().level() == level
                && pos == view.dinosaur().position() ? view.deck() : null;
    }

    private record View(LocalPlayer player, LivingEntity dinosaur, ClientSubLevel deck, @Nullable RiderAngles angles) {
    }

    private record RiderAngles(float yaw, float pitch, float previousYaw, float previousPitch,
            float bodyYaw, float previousBodyYaw, float headYaw, float previousHeadYaw) {
        private RiderAngles(LocalPlayer player) {
            this(player.getYRot(), player.getXRot(), player.yRotO, player.xRotO,
                    player.yBodyRot, player.yBodyRotO, player.yHeadRot, player.yHeadRotO);
        }

        private void restore(LocalPlayer player) {
            player.setYRot(this.yaw);
            player.setXRot(this.pitch);
            player.yRotO = this.previousYaw;
            player.xRotO = this.previousPitch;
            player.yBodyRot = this.bodyYaw;
            player.yBodyRotO = this.previousBodyYaw;
            player.yHeadRot = this.headYaw;
            player.yHeadRotO = this.previousHeadYaw;
        }
    }
}
