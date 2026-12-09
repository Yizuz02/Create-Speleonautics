package com.speleonautics.compat.subterranodon;

import com.speleonautics.Speleonautics;
import java.lang.reflect.Constructor;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.ModConfigSpec.ConfigValue;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

@EventBusSubscriber(modid = Speleonautics.MOD_ID, value = Dist.CLIENT)
public final class ThrusterClientEffects {
    private static final ResourceLocation START_SOUND =
            ResourceLocation.fromNamespaceAndPath("createthrusters", "block.thruster.heat");
    private static final ResourceLocation RUN_SOUND =
            ResourceLocation.fromNamespaceAndPath("createthrusters", "block.thruster.idle");
    private static final ConfigValue<Double> MAX_VOLUME = ThrusterFuel.config("CLIENT", "thrusterMaxVolume");
    private static final ConfigValue<Double> PARTICLE_SCALE = ThrusterFuel.config("CLIENT", "thrusterParticleScale");
    private static final ConfigValue<Boolean> SOFT_PLUME = ThrusterFuel.config("CLIENT", "useThrusterPlumeV2Renderer");
    private static final ConfigValue<Boolean> ENABLE_PARTICLES = ThrusterFuel.config("SERVER", "enableThrusterParticles");
    private static final ConfigValue<Double> PARTICLE_INTENSITY = ThrusterFuel.config("SERVER", "thrusterParticleIntensity");
    private static final Map<LivingEntity, EngineSound> SOUNDS = new HashMap<>();
    private static final Map<LivingEntity, BodyPose> BODY_POSES = new WeakHashMap<>();
    private static @Nullable PlumeParticle plumeParticle = resolvePlumeParticle();

    private ThrusterClientEffects() {
    }

    @SubscribeEvent
    public static void tickExhaust(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity bird) || !(bird.level() instanceof ClientLevel level)) {
            return;
        }
        var output = ThrusterFlight.output(bird);
        var camera = Minecraft.getInstance().getCameraEntity();
        if (!output.active() || camera == null || camera.distanceToSqr(bird) > 64 * 64) {
            return;
        }
        float throttle = output.mode().throttle();
        float maxVolume = ThrusterFuel.value(MAX_VOLUME, 1.0).floatValue();
        if (maxVolume > 0 && !SOUNDS.containsKey(bird)) {
            BuiltInRegistries.SOUND_EVENT.getOptional(RUN_SOUND).ifPresent(sound -> {
                BuiltInRegistries.SOUND_EVENT.getOptional(START_SOUND).ifPresent(start ->
                        level.playLocalSound(bird.getX(), bird.getY(), bird.getZ(), start, SoundSource.BLOCKS,
                                (0.18F + throttle * 0.65F) * maxVolume, 0.92F, false));
                var loop = new EngineSound(bird, sound);
                SOUNDS.put(bird, loop);
                Minecraft.getInstance().getSoundManager().queueTickingSound(loop);
            });
        }
        if (ThrusterFuel.value(ENABLE_PARTICLES, true)) {
            double intensity = ThrusterFuel.value(PARTICLE_INTENSITY, 1.0) * ThrusterFuel.value(PARTICLE_SCALE, 1.0);
            if (intensity > 0) {
                spawnPlumes(bird, level, output, throttle, intensity);
            }
        }
    }

    @SubscribeEvent
    public static void removeStoppedSounds(ClientTickEvent.Post event) {
        SOUNDS.values().removeIf(sound -> sound.isStopped() || sound.bird.level() != Minecraft.getInstance().level);
    }

    static void updateBodyPose(LivingEntity bird, Matrix4f pose) {
        BODY_POSES.put(bird, new BodyPose(bird.tickCount, new Matrix4f(pose)));
    }

    private static void spawnPlumes(LivingEntity bird, ClientLevel level, ThrusterFlight.Output output,
            float throttle, double intensity) {
        boolean softPlume = ThrusterFuel.value(SOFT_PLUME, true);
        int color = output.color() != 0 ? output.color() : softPlume ? 0x1f8cff : 0xfff2d1;
        var mode = output.mode();
        Vec3 modelDirection = ThrusterExhaust.modelDirection(mode);
        BodyPose pose = BODY_POSES.get(bird);
        Matrix4f body = pose != null && bird.tickCount - pose.tick() <= 2 ? pose.transform() : null;
        Vec3 aim = body == null ? modelDirection
                : new Vec3(body.transformDirection(modelDirection.toVector3f()));
        Vec3 direction = ThrusterExhaust.toWorldDirection(bird, aim).normalize();
        double range = ThrusterExhaust.range(mode);
        for (int side = -1; side <= 1; side += 2) {
            Vec3 modelNozzle = ThrusterExhaust.modelNozzle(side);
            Vec3 bodyNozzle = body == null ? ThrusterExhaust.BODY_PIVOT.add(modelNozzle)
                    : new Vec3(body.transformPosition(modelNozzle.toVector3f()));
            Vec3 nozzle = ThrusterExhaust.toWorldPoint(bird, bodyNozzle);
            double clear = nozzle.distanceTo(ThrusterExhaust.clip(bird, nozzle, nozzle.add(direction.scale(range))));
            if (clear < 0.12) {
                continue;
            }
            int samples = Math.min(softPlume ? 3 : 12, Math.max(1, Mth.ceil((softPlume ? 3 : 8)
                    * intensity * clear / range)));
            for (int i = 0; i < samples; i++) {
                float progress = i == 0 ? 0 : (i + level.random.nextFloat() * 0.35F) / samples;
                Vec3 point = nozzle.add(direction.scale(progress * Math.max(0, clear - 0.12)));
                double drift = (1.35 + throttle * 3.15) * Mth.clamp((clear - progress * clear) / 0.75, 0.05, 1);
                level.addParticle(particle(color, progress), point.x, point.y, point.z,
                        direction.x * drift, direction.y * drift, direction.z * drift);
            }
        }
    }

    private static ParticleOptions particle(int color, float progress) {
        PlumeParticle plume = plumeParticle;
        if (plume != null) {
            try {
                return (ParticleOptions) plume.constructor.newInstance((color >> 16 & 255) / 255F,
                        (color >> 8 & 255) / 255F, (color & 255) / 255F, plume.mode, plume.palette, progress);
            } catch (ReflectiveOperationException | LinkageError exception) {
                Speleonautics.LOGGER.warn("[Subterranodon] Could not create a Gadgets & Gizmos exhaust particle", exception);
                plumeParticle = null;
            }
        }
        return ParticleTypes.CLOUD;
    }

    private static @Nullable PlumeParticle resolvePlumeParticle() {
        if (!ModList.get().isLoaded("createthrusters")) {
            return null;
        }
        try {
            Class<?> options = Class.forName("com.rieno.gadgetsandgizmos.particle.ColoredCloudParticleOptions");
            Class<?> mode = Class.forName("com.rieno.gadgetsandgizmos.content.PlumeRainbow$Mode");
            Class<?> palette = Class.forName("com.rieno.gadgetsandgizmos.content.PlumeRainbow$Palette");
            return new PlumeParticle(options.getConstructor(float.class, float.class, float.class, mode, palette, float.class),
                    mode.getField("OFF").get(null), palette.getField("NORMAL").get(null));
        } catch (ReflectiveOperationException | LinkageError exception) {
            Speleonautics.LOGGER.warn("[Subterranodon] Could not resolve the Gadgets & Gizmos exhaust particle", exception);
            return null;
        }
    }

    private record PlumeParticle(Constructor<?> constructor, Object mode, Object palette) {
    }

    private record BodyPose(int tick, Matrix4f transform) {
    }

    private static final class EngineSound extends AbstractTickableSoundInstance {
        private final LivingEntity bird;
        private float smoothedVolume;

        private EngineSound(LivingEntity bird, SoundEvent sound) {
            super(sound, SoundSource.BLOCKS, RandomSource.create());
            this.bird = bird;
            this.looping = true;
            this.pitch = 0.92F;
            this.volume = 0.001F;
            updatePosition();
        }

        @Override
        public void tick() {
            if (!this.bird.isAlive() || this.bird.level() != Minecraft.getInstance().level) {
                stop();
                return;
            }
            var output = ThrusterFlight.output(this.bird);
            float throttle = output.mode().throttle();
            float target = output.active()
                    ? (0.06F + 1.45F * throttle * throttle * throttle) * ThrusterFuel.value(MAX_VOLUME, 1.0).floatValue()
                    : 0;
            this.smoothedVolume += (target - this.smoothedVolume) * 0.18F;
            this.volume = Math.max(0.001F, this.smoothedVolume);
            updatePosition();
            if (target == 0 && this.smoothedVolume < 0.01F) {
                stop();
            }
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        private void updatePosition() {
            this.x = this.bird.getX();
            this.y = this.bird.getY();
            this.z = this.bird.getZ();
        }
    }
}
