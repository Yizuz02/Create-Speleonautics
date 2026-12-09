package com.speleonautics.compat.subterranodon;

import com.speleonautics.Speleonautics;
import java.lang.reflect.Method;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.ModConfigSpec.ConfigValue;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

public final class ThrusterFuel {
    private static @Nullable Integration integration = resolve();

    private ThrusterFuel() {
    }

    private static @Nullable Integration resolve() {
        if (!ModList.get().isLoaded("createthrusters")) {
            return null;
        }
        try {
            var profiles = Class.forName("com.rieno.gadgetsandgizmos.util.ThrusterFuelData");
            var lookup = profiles.getMethod("getProfile", Fluid.class);
            var profile = lookup.getReturnType();
            var oxidizedFuel = Class.forName("com.rieno.gadgetsandgizmos.util.OxidizedFuel");
            return new Integration(lookup, profile.getMethod("burnTimeTicksPerBucket"), profile.getMethod("weight"),
                    profile.getMethod("propulsionMultiplier"), profile.getMethod("particleStyle"),
                    oxidizedFuel.getMethod("isOxidized", FluidStack.class),
                    oxidizedFuel.getMethod("propulsionMultiplier"));
        } catch (ReflectiveOperationException | LinkageError exception) {
            Speleonautics.LOGGER.warn("[Subterranodon] Could not resolve the Create Thrusters fuel registry", exception);
            return null;
        }
    }

    public static boolean accepts(FluidStack fluid) {
        return profile(fluid) != null;
    }

    static @Nullable Profile profile(FluidStack fluid) {
        Integration addon = integration;
        if (fluid.isEmpty() || addon == null) {
            return null;
        }
        try {
            Object profile = addon.lookup.invoke(null, fluid.getFluid());
            if (profile == null) {
                return null;
            }
            double burnTime = (double) addon.burnTime.invoke(profile);
            double weight = (double) addon.weight.invoke(profile);
            double power = (double) addon.power.invoke(profile);
            if ((boolean) addon.isOxidized.invoke(null, fluid)) {
                power *= (double) addon.oxidizedPower.invoke(null);
            }
            if (Double.isFinite(power) && power > 0 && Double.isFinite(burnTime * weight)) {
                return new Profile(Math.max(1, burnTime * weight), power, (String) addon.style.invoke(profile));
            }
            return null;
        } catch (ReflectiveOperationException | LinkageError exception) {
            Speleonautics.LOGGER.warn("[Subterranodon] Could not read a Create Thrusters fuel profile", exception);
            integration = null;
            return null;
        }
    }

    static <T> @Nullable ConfigValue<T> config(String section, String name) {
        if (!ModList.get().isLoaded("createthrusters")) {
            return null;
        }
        try {
            Object config = Class.forName("com.rieno.gadgetsandgizmos.config.CTConfigs").getField(section).get(null);
            @SuppressWarnings("unchecked")
            var value = (ConfigValue<T>) config.getClass().getField(name).get(config);
            return value;
        } catch (ReflectiveOperationException | LinkageError exception) {
            Speleonautics.LOGGER.warn("[Subterranodon] Could not read Gadgets & Gizmos setting {}", name, exception);
            return null;
        }
    }

    static <T> T value(@Nullable ConfigValue<T> config, T fallback) {
        try {
            return config == null ? fallback : config.get();
        } catch (IllegalStateException unloadedConfig) {
            return fallback;
        }
    }

    record Profile(double effectiveBurnTime, double power, String plumeStyle) {
    }

    private record Integration(Method lookup, Method burnTime, Method weight, Method power, Method style,
            Method isOxidized, Method oxidizedPower) {
    }
}
