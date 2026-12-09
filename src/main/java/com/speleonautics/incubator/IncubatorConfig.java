package com.speleonautics.incubator;

import java.util.List;
import java.util.regex.Pattern;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.ModConfigSpec;

final class IncubatorConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    private static final Pattern HEAT_ENTRY = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+=[0-9]{1,2}");
    static final ModConfigSpec.IntValue BASE_TICKS = integer("baselineTicks", 108000, 1, 10000000);
    static final ModConfigSpec.IntValue NEST_MIN = integer("minimumNestRpm", 8, 1, 1024);
    static final ModConfigSpec.IntValue FAN_MIN = integer("minimumFanRpm", 8, 1, 1024);
    static final ModConfigSpec.IntValue FAN_RATED = BUILDER.comment("Fan speeds above this increase the humidity target.")
            .defineInRange("fanRatedRpm", 32, 1, 1024);
    static final ModConfigSpec.IntValue FAN_SATURATION = BUILDER.comment("Fan speed at which the humidity target reaches 100 percent.")
            .defineInRange("fanSaturationRpm", 96, 2, 1024);
    static final ModConfigSpec.DoubleValue NEST_STRESS = decimal("nestStress", 4, 0, 1024);
    static final ModConfigSpec.DoubleValue FAN_STRESS = decimal("fanStress", 2, 0, 1024);
    static final ModConfigSpec.DoubleValue REDUCTION = decimal("visualReduction", 1, 1, 256);
    static final ModConfigSpec.ConfigValue<List<? extends Double>> KINETIC =
            series("kineticMultipliers", "Values at 0, 8, 16, 32, 64, 128 and 256 RPM.",
                    List.of(0., 1.5, 2., 3., 4., 4.5, 5.), 0, 128);
    static final ModConfigSpec.IntValue PASSIVE_HEAT = integer("passiveHeat", 1, 0, 99);
    static final ModConfigSpec.IntValue HEATED_HEAT = integer("heatedHeat", 2, 0, 99);
    static final ModConfigSpec.IntValue SUPERHEATED_HEAT = integer("superheatedHeat", 3, 0, 99);
    static final ModConfigSpec.ConfigValue<List<? extends String>> HEAT_OVERRIDES =
            BUILDER.comment("Block ID overrides in namespace:block=value format. An override applies to every state.")
                    .defineListAllowEmpty("heatOverrides", List.of("alexscaves:primal_magma=1"),
                            () -> "alexscaves:primal_magma=1", value -> value instanceof String s && HEAT_ENTRY.matcher(s).matches());
    static final ModConfigSpec.ConfigValue<List<? extends Double>> THRESHOLDS =
            series("temperatureThresholds", "Ascending lower bounds for warm, optimal, high and excessive.",
                    List.of(1., 4., 7., 10.), 0.01, 891);
    static final ModConfigSpec.ConfigValue<List<? extends Double>> TEMPERATURE =
            series("temperatureMultipliers", "Cold, warm, optimal, high and excessive. Excessive always halts incubation.",
                    List.of(0., 0.65, 1.25, 0.5, 0.), 0, 128);
    static final ModConfigSpec.DoubleValue HEATING = decimal("heatingUnitsPerTick", 0.009, 0.0001, 2);
    static final ModConfigSpec.DoubleValue COOLING = decimal("coolingUnitsPerTick", 0.006, 0.0001, 2);
    static final ModConfigSpec.DoubleValue VENTING = decimal("openCoolingFactor", 4, 1, 32);
    static final ModConfigSpec.DoubleValue HUMIDITY_TARGET = decimal("humidityTarget", 70, 0, 100);
    static final ModConfigSpec.DoubleValue HUMIDITY_AMBIENT = decimal("ambientHumidity", 15, 0, 100);
    static final ModConfigSpec.DoubleValue HUMIDITY_RECOVERY = decimal("humidityRecoveryPerTick", 0.23, 0.001, 10);
    static final ModConfigSpec.DoubleValue HUMIDITY_LOSS = decimal("humidityLossPerTick", 0.025, 0.001, 10);
    static final ModConfigSpec.ConfigValue<List<? extends Double>> HUMIDITY =
            series("humidityMultipliers", "Lower bounds 0, 20, 40, 60, 81 and 91 percent.",
                    List.of(0., 0.5, 0.8, 1., 0.8, 0.5), 0, 128);
    static final ModConfigSpec.IntValue TANK_CAPACITY = integer("waterTankCapacity", 1000, 1, 64000);
    static final ModConfigSpec.DoubleValue WATER_PER_SECOND = decimal("waterPerSecond", 10, 0, 100);
    static final ModConfigSpec.IntValue GRACE = integer("overheatGraceTicks", 200, 0, 100000);
    static final ModConfigSpec.IntValue COOKING = integer("cookingTicks", 1200, 1, 1000000);
    static final ModConfigSpec.DoubleValue HEAT_RECOVERY = decimal("thermalRecoveryPerTick", 0.5, 0.001, 100);
    static final ModConfigSpec.IntValue IMPRINTABLE_TICKS = integer("imprintableTicks", 24000, 1, 24000);
    private static final ModConfigSpec.ConfigValue<List<? extends String>>[] FOODS = foodArray();
    private static final ModConfigSpec.IntValue[] FOOD_COUNTS = new ModConfigSpec.IntValue[Species.values().length];
    static final ModConfigSpec SPEC;

    static {
        BUILDER.push("imprinting");
        for (Species species : Species.values()) {
            BUILDER.push(species.id);
            FOODS[species.ordinal()] = BUILDER.defineList("foods", species.foods, () -> species.foods.getFirst(),
                    value -> value instanceof String id && ResourceLocation.tryParse(id) != null);
            FOOD_COUNTS[species.ordinal()] = integer("count", species.feedings, 1, 64);
            BUILDER.pop();
        }
        BUILDER.pop();
        SPEC = BUILDER.build();
    }

    @SuppressWarnings("unchecked")
    private static ModConfigSpec.ConfigValue<List<? extends String>>[] foodArray() {
        return (ModConfigSpec.ConfigValue<List<? extends String>>[]) new ModConfigSpec.ConfigValue<?>[Species.values().length];
    }

    static List<? extends String> foods(Species species) {
        return FOODS[species.ordinal()].get();
    }

    static int foodCount(Species species) {
        return FOOD_COUNTS[species.ordinal()].get();
    }

    private static ModConfigSpec.DoubleValue decimal(String name, double value, double min, double max) {
        return BUILDER.defineInRange(name, value, min, max);
    }

    private static ModConfigSpec.IntValue integer(String name, int value, int min, int max) {
        return BUILDER.defineInRange(name, value, min, max);
    }

    private static ModConfigSpec.ConfigValue<List<? extends Double>> series(String name, String comment,
            List<Double> defaults, double min, double max) {
        return BUILDER.comment(comment).defineList(List.of(name), () -> defaults, defaults::getFirst,
                value -> value instanceof Double number && number >= min && number <= max,
                ModConfigSpec.Range.of(defaults.size(), defaults.size()));
    }

    static <T> T safe(ModConfigSpec.ConfigValue<T> value) {
        return SPEC.isLoaded() ? value.get() : value.getDefault();
    }

    private IncubatorConfig() {
    }
}
