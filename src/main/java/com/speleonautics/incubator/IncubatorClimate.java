package com.speleonautics.incubator;

import com.simibubi.create.api.boiler.BoilerHeater;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

final class IncubatorClimate {
    enum Temperature { COLD, WARM, OPTIMAL, HIGH, EXCESSIVE }

    static final int EXCESS_HUMIDITY = 81;
    private static final int[] SPEEDS = {0, 8, 16, 32, 64, 128, 256};
    double temperature;
    double humidity;
    double waterRemainder;
    int heat;
    boolean mist;

    void sampleHeat(Level level, BlockPos center) {
        int total = 0;
        List<? extends String> overrides = IncubatorConfig.HEAT_OVERRIDES.get();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                pos.setWithOffset(center, x, -1, z);
                BlockState state = level.getBlockState(pos);
                total += heatAt(level, pos, state, overrides);
            }
        }
        heat = total;
    }

    private static int heatAt(Level level, BlockPos pos, BlockState state, List<? extends String> overrides) {
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        for (String override : overrides) {
            int separator = override.indexOf('=');
            if (separator == id.length() && override.startsWith(id)) {
                return Integer.parseInt(override, separator + 1, override.length(), 10);
            }
        }
        float heat = BoilerHeater.findHeat(level, pos, state);
        if (heat < BoilerHeater.PASSIVE_HEAT) return 0;
        if (heat == BoilerHeater.PASSIVE_HEAT) return IncubatorConfig.PASSIVE_HEAT.get();
        return heat >= 2 ? IncubatorConfig.SUPERHEATED_HEAT.get() : IncubatorConfig.HEATED_HEAT.get();
    }

    void tick(boolean sealed, HumidityFanBlockEntity fan) {
        double targetHeat = sealed ? heat : 0;
        double change = temperature < targetHeat ? IncubatorConfig.HEATING.get()
                : IncubatorConfig.COOLING.get() * (sealed ? 1 : IncubatorConfig.VENTING.get());
        temperature = approach(temperature, targetHeat, change);

        double loss = IncubatorConfig.HUMIDITY_LOSS.get() * (sealed ? 1 : 4);
        if (condition() == Temperature.EXCESSIVE) loss *= 3;
        humidity = approach(humidity, IncubatorConfig.HUMIDITY_AMBIENT.get(), loss);
        mist = false;
        if (!sealed || fan == null || fan.availableWater() == 0) return;
        double rpm = Math.abs(fan.getSpeed());
        if (rpm < IncubatorConfig.FAN_MIN.get()) return;
        double targetHumidity = humidityTarget(rpm);
        if (humidity >= targetHumidity) return;

        double circulation = 1.75 * rpm / (rpm + 24);
        double maximum = IncubatorConfig.HUMIDITY_RECOVERY.get();
        double humidification = Math.min(maximum * circulation, targetHumidity - humidity);
        double water = Math.min(IncubatorConfig.WATER_PER_SECOND.get() / 20, fan.availableWater());
        water *= Math.min(1, humidification / maximum);
        if (water <= 0) return;
        waterRemainder += water;
        int amount = (int) waterRemainder;
        if (amount > 0) waterRemainder -= fan.consumeWater(amount);
        humidity = Mth.clamp(humidity + humidification, 0, 100);
        mist = true;
    }

    static double humidityTarget(double rpm) {
        double rated = Math.max(IncubatorConfig.FAN_RATED.get(), IncubatorConfig.FAN_MIN.get());
        double saturated = Math.max(IncubatorConfig.FAN_SATURATION.get(), rated + 1);
        double overdrive = Mth.clamp((rpm - rated) / (saturated - rated), 0, 1);
        return Mth.lerp(overdrive, IncubatorConfig.HUMIDITY_TARGET.get(), 100);
    }

    Temperature condition() {
        List<? extends Double> thresholds = IncubatorConfig.THRESHOLDS.get();
        double warm = thresholds.get(0);
        double optimal = Math.max(warm + 0.01, thresholds.get(1));
        double high = Math.max(optimal + 0.01, thresholds.get(2));
        if (temperature + 1e-6 >= excessiveThreshold(thresholds)) return Temperature.EXCESSIVE;
        if (temperature + 1e-6 >= high) return Temperature.HIGH;
        if (temperature + 1e-6 >= optimal) return Temperature.OPTIMAL;
        return temperature + 1e-6 >= warm ? Temperature.WARM : Temperature.COLD;
    }

    static double excessiveThreshold(List<? extends Double> thresholds) {
        double threshold = thresholds.getFirst();
        for (int i = 1; i < thresholds.size(); i++) {
            threshold = Math.max(threshold + 0.01, thresholds.get(i));
        }
        return threshold;
    }

    double incubationRate(float signedRpm) {
        double rpm = Math.abs(signedRpm);
        if (rpm < IncubatorConfig.NEST_MIN.get() || condition() == Temperature.EXCESSIVE) return 0;
        int humidityRange = humidity < 20 ? 0 : humidity < 40 ? 1 : humidity < 60 ? 2
                : humidity < EXCESS_HUMIDITY ? 3 : humidity < 91 ? 4 : 5;
        return kineticMultiplier(rpm) * IncubatorConfig.TEMPERATURE.get().get(condition().ordinal())
                * IncubatorConfig.HUMIDITY.get().get(humidityRange);
    }

    static double kineticMultiplier(double rpm) {
        List<? extends Double> values = IncubatorConfig.KINETIC.get();
        for (int i = 1; i < SPEEDS.length; i++) {
            if (rpm <= SPEEDS[i]) {
                return Mth.lerp((rpm - SPEEDS[i - 1]) / (SPEEDS[i] - SPEEDS[i - 1]), values.get(i - 1), values.get(i));
            }
        }
        return values.getLast();
    }

    private static double approach(double value, double target, double step) {
        return value < target ? Math.min(target, value + step) : Math.max(target, value - step);
    }

    void write(CompoundTag tag) {
        tag.putDouble("Temperature", temperature);
        tag.putDouble("Humidity", humidity);
        tag.putDouble("WaterRemainder", waterRemainder);
    }

    void read(CompoundTag tag) {
        temperature = Math.max(0, tag.getDouble("Temperature"));
        humidity = Mth.clamp(tag.getDouble("Humidity"), 0, 100);
        waterRemainder = Mth.clamp(tag.getDouble("WaterRemainder"), 0, 1);
    }
}
