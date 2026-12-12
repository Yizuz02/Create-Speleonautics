package com.speleonautics.compat.harness;

import com.mojang.serialization.Codec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3d;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/** Body part coordinates in Minecraft model pixels and radians. */
public record HarnessTorsoPose(float x, float y, float z, float pitch, float sway, float roll, float sit) {
    public static final HarnessTorsoPose STANDING = new HarnessTorsoPose(0, -17, 0, 0, 0, 0, 0);
    private static final double MODEL_FLOOR = 1.501;
    private static final String LEG_SOLVER = "com.github.alexthe666.citadel.animation.LegSolver";
    // Two pixels above the decorative platform keep the two surfaces apart.
    private static final double DECK_FROM_BODY = -21.5 / 16;
    private static final double DECK_VERTICAL_OFFSET = 14.0 / 16;
    static final float SIT_DROP = 18f / 16;

    private static final ClassValue<java.util.Optional<LegAccess>> LEGS = new ClassValue<>() {
        @Override
        protected java.util.Optional<LegAccess> computeValue(Class<?> type) {
            try {
                var solver = type.getField("legSolver");
                Class<?> legSolver = Class.forName(LEG_SOLVER, false, type.getClassLoader());
                var legs = legSolver.getField("legs");
                var height = legs.getType().getComponentType().getMethod("getHeight", float.class);
                return java.util.Optional.of(new LegAccess(solver, legs, height));
            } catch (ReflectiveOperationException | LinkageError ignored) {
                return java.util.Optional.empty();
            }
        }
    };

    static HarnessTorsoPose target(LivingEntity dinosaur, float sit) {
        float walk = dinosaur.walkAnimation.position();
        float stride = Mth.clamp(dinosaur.walkAnimation.speed(), 0, 1) * (1 - sit);
        float phase = walk * 0.8f;
        float bob = Mth.cos(dinosaur.tickCount * 0.1f - 1) - Math.abs(Mth.cos(phase - 1.5f) * 4 * stride);
        float legDrop = LEGS.get(dinosaur.getClass()).map(access -> access.drop(dinosaur)).orElse(0f);
        return new HarnessTorsoPose(0, -17 + 18 * sit + bob + legDrop, -sit,
                Mth.sin(phase - 1.5f) * 0.10f * stride,
                Mth.cos(phase) * 0.24f * stride,
                Mth.clamp(Mth.cos(phase + 1) * 0.4f * stride, -0.22f, 0.22f), sit);
    }

    HarnessTorsoPose withSit(float progress) {
        float change = progress - sit;
        return new HarnessTorsoPose(x, y + 18 * change, z - change, pitch, sway, roll, progress);
    }

    HarnessTorsoPose interpolate(HarnessTorsoPose target, float fraction) {
        return new HarnessTorsoPose(Mth.lerp(fraction, x, target.x), Mth.lerp(fraction, y, target.y),
                Mth.lerp(fraction, z, target.z), Mth.lerp(fraction, pitch, target.pitch),
                Mth.lerp(fraction, sway, target.sway), Mth.lerp(fraction, roll, target.roll),
                Mth.lerp(fraction, sit, target.sit));
    }

    public HarnessDeckPose deck(Vec3 feet, float yaw, float scale) {
        Quaterniond model = modelToWorld(yaw);
        Vector3d pivot = model.transform(new Vector3d(x / 16.0, y / 16.0 - MODEL_FLOOR, z / 16.0).mul(scale));
        Quaterniond body = model.mul(new Quaterniond().rotationZYX(roll, sway, pitch));
        Vector3d mount = body.transform(new Vector3d(0, DECK_FROM_BODY * scale, 0));
        return new HarnessDeckPose(feet.add(pivot.x + mount.x, pivot.y + mount.y + DECK_VERTICAL_OFFSET, pivot.z + mount.z),
                body.rotateX(Math.PI));
    }

    public static HarnessTorsoPose fromDeck(HarnessDeckPose deck, Vec3 feet, float yaw, float scale, float sit) {
        Quaterniond body = new Quaterniond(deck.orientation()).rotateX(-Math.PI);
        Vector3d mount = body.transform(new Vector3d(0, DECK_FROM_BODY * scale, 0));
        Quaterniond inverseModel = modelToWorld(yaw).invert();
        Vec3 relative = deck.origin().subtract(feet);
        Vector3d point = inverseModel.transform(new Vector3d(relative.x - mount.x,
                relative.y - mount.y - DECK_VERTICAL_OFFSET, relative.z - mount.z)).div(scale);
        var rotation = new Matrix3d().rotation(inverseModel.mul(body));
        double yawCos = Math.hypot(rotation.m00(), rotation.m01());
        float pitch = yawCos > 1e-7 ? (float) Math.atan2(rotation.m12(), rotation.m22()) : 0;
        float roll = (float) (yawCos > 1e-7 ? Math.atan2(rotation.m01(), rotation.m00())
                : Math.atan2(-rotation.m10(), rotation.m11()));
        return new HarnessTorsoPose((float) (point.x * 16), (float) ((point.y + MODEL_FLOOR) * 16),
                (float) (point.z * 16), pitch, (float) Math.atan2(-rotation.m02(), yawCos), roll, sit);
    }

    private static Quaterniond modelToWorld(float yaw) {
        return new Quaterniond().rotationY(Math.toRadians(180 - yaw)).rotateZ(Math.PI);
    }

    private record LegAccess(java.lang.reflect.Field solver, java.lang.reflect.Field legs,
            java.lang.reflect.Method height) {
        float drop(LivingEntity dinosaur) {
            try {
                Object[] pair = (Object[]) legs.get(solver.get(dinosaur));
                float left = (float) height.invoke(pair[0], 1f);
                float right = (float) height.invoke(pair[1], 1f);
                // The same smoothed maximum leg height used by the rider position.
                float overlap = Math.max(0.1f - Math.abs(left - right), 0f) / 0.1f;
                return (Math.max(left, right) + overlap * overlap * 0.025f) * 12.8f;
            } catch (ReflectiveOperationException | LinkageError ignored) {
                return 0;
            }
        }
    }

    public record Sample(HarnessTorsoPose previous, HarnessTorsoPose current) {
        public static final Sample DEFAULT = new Sample(STANDING, STANDING);
        public static final StreamCodec<RegistryFriendlyByteBuf, Sample> STREAM_CODEC = StreamCodec.of(
                (buf, sample) -> {
                    write(buf, sample.previous);
                    write(buf, sample.current);
                }, buf -> new Sample(read(buf), read(buf)));
        // The saved deck already stores its full transform. Persist the accepted sit progress for its carrier.
        public static final Codec<Sample> CODEC = Codec.floatRange(0, 1).xmap(sit -> {
            var pose = STANDING.withSit(sit);
            return new Sample(pose, pose);
        }, sample -> sample.current.sit);

        private static void write(RegistryFriendlyByteBuf buf, HarnessTorsoPose pose) {
            buf.writeFloat(pose.x).writeFloat(pose.y).writeFloat(pose.z)
                    .writeFloat(pose.pitch).writeFloat(pose.sway).writeFloat(pose.roll).writeFloat(pose.sit);
        }

        private static HarnessTorsoPose read(RegistryFriendlyByteBuf buf) {
            return new HarnessTorsoPose(buf.readFloat(), buf.readFloat(), buf.readFloat(),
                    buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat());
        }

        public HarnessTorsoPose at(float fraction) {
            return previous.interpolate(current, Mth.clamp(fraction, 0, 1));
        }
    }
}
