package com.speleonautics.ponder;

import net.createmod.ponder.foundation.PonderScene;
import net.minecraft.world.phys.Vec3;

public interface PonderCameraPan {
    void speleonautics$setPan(Vec3 offset);

    static void set(PonderScene scene, Vec3 offset) {
        ((PonderCameraPan) scene.getTransform()).speleonautics$setPan(offset);
    }
}
