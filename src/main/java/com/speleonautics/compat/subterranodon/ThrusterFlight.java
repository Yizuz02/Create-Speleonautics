package com.speleonautics.compat.subterranodon;

import com.speleonautics.Speleonautics;
import com.speleonautics.entities.ModAttachments;
import com.speleonautics.items.ThrusterHarnessItem;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.neoforged.neoforge.common.ModConfigSpec.ConfigValue;
import org.jetbrains.annotations.Nullable;

public final class ThrusterFlight {
    private static final int ENGINES = 2;
    private static final double DEFAULT_ENGINE_THRUST = 900;
    private static final double DEFAULT_FUEL_USE = 5.6;
    private static final double ASCENT_THROTTLE = 0.60;
    private static final double FOSSIL_REGULATOR_SAVINGS_PER_LEVEL = 0.10;
    private static final double CRETACEOUS_OVERDRIVE_SPEED_PER_LEVEL = 0.15;
    private static final ResourceKey<Enchantment> FOSSIL_REGULATOR = ResourceKey.create(Registries.ENCHANTMENT,
            ResourceLocation.fromNamespaceAndPath(Speleonautics.MOD_ID, "fossil_regulator"));
    private static final ResourceKey<Enchantment> CRETACEOUS_OVERDRIVE = ResourceKey.create(Registries.ENCHANTMENT,
            ResourceLocation.fromNamespaceAndPath(Speleonautics.MOD_ID, "cretaceous_overdrive"));
    private static final ConfigValue<Double> BASE_THRUST =
            ThrusterFuel.config("COMMON", "thrusterBaseThrust");
    private static final ConfigValue<Double> BASE_FUEL_USE =
            ThrusterFuel.config("COMMON", "thrusterBaseFuelUsePerTick");
    private static final ConfigValue<Double> FUEL_EXPONENT =
            ThrusterFuel.config("COMMON", "thrusterFuelThrottleExponent");

    private ThrusterFlight() {
    }

    public static ItemStack harness(Entity bird) {
        return bird.hasData(ModAttachments.THRUSTER_HARNESS)
                ? bird.getData(ModAttachments.THRUSTER_HARNESS) : ItemStack.EMPTY;
    }

    public static void setHarness(Entity bird, ItemStack stack) {
        bird.removeData(ModAttachments.THRUSTER_BURN_REMAINDER);
        if (stack.isEmpty()) {
            bird.removeData(ModAttachments.THRUSTER_HARNESS);
            bird.removeData(ModAttachments.THRUSTER_CONTROLS);
            bird.removeData(ModAttachments.THRUSTER_OUTPUT);
        } else {
            bird.setData(ModAttachments.THRUSTER_HARNESS, stack.copyWithCount(1));
            var profile = ThrusterFuel.profile(ThrusterHarnessItem.fuel(stack));
            updateOutput(bird, stack, profile, Mode.IDLE);
        }
    }

    static @Nullable TamableAnimal equippedMount(Player rider) {
        if (rider.getVehicle() instanceof TamableAnimal bird && SubterranodonCargo.isSubterranodon(bird)
                && bird.isAlive() && bird.isOwnedBy(rider) && bird.getControllingPassenger() == rider && !harness(bird).isEmpty()) {
            return bird;
        }
        return null;
    }

    public static void setControls(TamableAnimal bird, Player rider, boolean ascend, boolean boost) {
        bird.setData(ModAttachments.THRUSTER_CONTROLS,
                new Controls(rider.getUUID(), bird.level().getGameTime() + 8, ascend, boost));
    }

    public static boolean hasAscentFuel(TamableAnimal bird) {
        if (bird.isInWaterOrBubble()) {
            return false;
        }
        var fuel = ThrusterHarnessItem.fuel(harness(bird));
        return bird.level().isClientSide ? !fuel.isEmpty() && output(bird).thrust > 0 : ThrusterFuel.profile(fuel) != null;
    }

    public static Output output(Entity bird) {
        return bird.hasData(ModAttachments.THRUSTER_OUTPUT) ? bird.getData(ModAttachments.THRUSTER_OUTPUT) : Output.OFF;
    }

    public static Output apply(TamableAnimal bird, Player rider, boolean descending, boolean flying) {
        if (!bird.hasData(ModAttachments.THRUSTER_HARNESS)) {
            return Output.OFF;
        }
        ItemStack equipped = harness(bird);
        var fuel = ThrusterHarnessItem.fuel(equipped);
        Mode mode = fuel.isEmpty() ? Mode.IDLE : requestedMode(bird, rider, descending, flying);
        if (!(bird.level() instanceof ServerLevel level)) {
            Output synced = output(bird);
            return new Output(synced.thrust, mode, 0, synced.speedFactor);
        }
        var profile = ThrusterFuel.profile(fuel);
        Mode previousMode = output(bird).mode;
        Output output = updateOutput(bird, equipped, profile, mode);
        if (profile == null || !output.active()) {
            return output;
        }

        double baseUse = ThrusterFuel.value(BASE_FUEL_USE, DEFAULT_FUEL_USE);
        double useRatio = (180.0 / profile.effectiveBurnTime())
                * Math.pow(mode.throttle(), ThrusterFuel.value(FUEL_EXPONENT, 1.35));
        double fuelMultiplier = 1 - FOSSIL_REGULATOR_SAVINGS_PER_LEVEL * enchantmentLevel(equipped, FOSSIL_REGULATOR);
        double fuelPerTick = ENGINES * baseUse * useRatio * fuelMultiplier;
        if (mode != previousMode) {
            Speleonautics.LOGGER.debug("[Subterranodon] Thruster harness on {} entered {} at {} mB/t and {} thrust",
                    bird.getUUID(), mode, fuelPerTick, output.thrust * mode.throttle());
        }
        int available = fuel.getAmount();
        double pending = bird.getData(ModAttachments.THRUSTER_BURN_REMAINDER) + fuelPerTick;
        int used = Math.min(available, (int) pending);
        bird.setData(ModAttachments.THRUSTER_BURN_REMAINDER, used == available ? 0.0 : pending - used);
        if (used > 0) {
            bird.setData(ModAttachments.THRUSTER_HARNESS,
                    ThrusterHarnessItem.withFuel(equipped, fuel.copyWithAmount(available - used)));
            if (available == used) {
                Speleonautics.LOGGER.info("[Subterranodon] Thruster harness on {} ran out of fuel", bird.getUUID());
            }
        }
        ThrusterExhaust.affectEntities(level, bird, mode, profile.power(), useRatio);
        return output;
    }

    public static void stop(Entity bird) {
        Output output = output(bird);
        if (output.active()) {
            bird.setData(ModAttachments.THRUSTER_OUTPUT, new Output(output.thrust, Mode.IDLE, output.color, output.speedFactor));
        }
    }

    private static Mode requestedMode(TamableAnimal bird, Player rider, boolean descending, boolean flying) {
        if (equippedMount(rider) != bird || bird.isInWaterOrBubble() || bird.isInSittingPose()
                || !bird.hasData(ModAttachments.THRUSTER_CONTROLS)) {
            return Mode.IDLE;
        }
        Controls controls = bird.getData(ModAttachments.THRUSTER_CONTROLS);
        if (!rider.getUUID().equals(controls.rider) || bird.level().getGameTime() >= controls.expiresAt) {
            return Mode.IDLE;
        }
        boolean ascend = controls.ascend && !descending;
        boolean boost = controls.boost && (ascend || flying && !bird.onGround()) && rider.zza > 0;
        return ascend ? (boost ? Mode.CLIMB_AND_BOOST : Mode.CLIMB) : (boost ? Mode.BOOST : Mode.IDLE);
    }

    private static int enchantmentLevel(ItemStack stack, ResourceKey<Enchantment> enchantment) {
        for (var entry : stack.getEnchantments().entrySet()) {
            if (entry.getKey().is(enchantment)) {
                return Math.min(3, entry.getIntValue());
            }
        }
        return 0;
    }

    private static Output updateOutput(Entity bird, ItemStack harness, ThrusterFuel.@Nullable Profile profile, Mode mode) {
        Output previous = output(bird);
        Output output = Output.OFF;
        if (profile != null) {
            double force = ENGINES * ThrusterFuel.value(BASE_THRUST, DEFAULT_ENGINE_THRUST) * profile.power();
            float speedFactor = (float) (1 + CRETACEOUS_OVERDRIVE_SPEED_PER_LEVEL
                    * enchantmentLevel(harness, CRETACEOUS_OVERDRIVE));
            output = new Output((float) Math.min(force, Float.MAX_VALUE), mode,
                    ThrusterExhaust.color(profile.plumeStyle()), speedFactor);
        }
        if (!output.equals(previous)) {
            bird.setData(ModAttachments.THRUSTER_OUTPUT, output);
        }
        return output;
    }

    public record Controls(@Nullable UUID rider, long expiresAt, boolean ascend, boolean boost) {
        public static final Controls IDLE = new Controls(null, 0, false, false);
    }

    public enum Mode {
        IDLE(0, 0), CLIMB(ASCENT_THROTTLE, 0), BOOST(0, 1), CLIMB_AND_BOOST(ASCENT_THROTTLE, 0.80);

        final double lift;
        final double forward;

        Mode(double lift, double forward) {
            this.lift = lift;
            this.forward = forward;
        }

        float throttle() {
            return (float) Math.hypot(this.lift, this.forward);
        }
    }

    public record Output(float thrust, Mode mode, int color, float speedFactor) {
        public static final Output OFF = new Output(0, Mode.IDLE, 0, 1);
        public static final StreamCodec<RegistryFriendlyByteBuf, Output> STREAM_CODEC = StreamCodec.of(
                (buffer, output) -> {
                    buffer.writeFloat(output.thrust);
                    buffer.writeEnum(output.mode);
                    buffer.writeInt(output.color);
                    buffer.writeFloat(output.speedFactor);
                },
                buffer -> new Output(buffer.readFloat(), buffer.readEnum(Mode.class), buffer.readInt(), buffer.readFloat()));

        public boolean active() {
            return this.thrust > 0 && this.mode != Mode.IDLE;
        }

        public boolean ascend() {
            return active() && this.mode.lift > 0;
        }

        // Convert the add-on's force to a speed for a ridden mob, calibrated at standard fuel and 900 force per engine.
        public double ascentSpeed() {
            double relativeLift = this.thrust * this.mode.lift / (ENGINES * DEFAULT_ENGINE_THRUST * ASCENT_THROTTLE);
            return Mth.clamp(0.25 * relativeLift * this.speedFactor, 0, 0.9);
        }

        public float speedMultiplier() {
            if (this.mode.forward <= 0) {
                return 1;
            }
            double relativeForward = this.thrust * this.mode.forward / (ENGINES * DEFAULT_ENGINE_THRUST);
            return (float) Mth.clamp((1 + 0.65 * relativeForward) * this.speedFactor, 1, 3);
        }
    }

    public interface PoweredAscent {
        boolean speleonautics$isPoweredAscent(Player rider);
    }
}
