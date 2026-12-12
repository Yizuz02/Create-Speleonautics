package com.speleonautics.compat.harness;

import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Vector3d;

public record HarnessDeckPose(Vec3 origin, Quaterniondc orientation) {
    public static HarnessDeckPose from(SubLevel deck, Pose3dc pose) {
        BlockPos center = deck.getPlot().getCenterBlock();
        Vec3 origin = pose.transformPosition(new Vec3(center.getX() + 0.5, center.getY() + 1, center.getZ() + 0.5));
        return new HarnessDeckPose(origin, new Quaterniond(pose.orientation()));
    }

    HarnessDeckPose move(Vec3 movement) {
        return new HarnessDeckPose(origin.add(movement), orientation);
    }

    HarnessDeckPose turn(Vec3 feet, float degrees) {
        Quaterniond turn = new Quaterniond().rotationY(Math.toRadians(-degrees));
        Vector3d relative = turn.transform(new Vector3d(origin.x - feet.x, origin.y - feet.y, origin.z - feet.z));
        return new HarnessDeckPose(feet.add(relative.x, relative.y, relative.z), turn.mul(orientation));
    }

    HarnessDeckPose interpolate(HarnessDeckPose target, double fraction) {
        return new HarnessDeckPose(origin.lerp(target.origin, fraction),
                new Quaterniond(orientation).slerp(target.orientation, fraction));
    }

    double angleTo(HarnessDeckPose target) {
        Quaterniondc a = orientation;
        Quaterniondc b = target.orientation;
        double dot = a.x() * b.x() + a.y() * b.y() + a.z() * b.z() + a.w() * b.w();
        return 2 * Math.acos(Math.min(1, Math.abs(dot)));
    }
}
