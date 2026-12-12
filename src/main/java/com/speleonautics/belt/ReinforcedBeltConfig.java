package com.speleonautics.belt;

import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class ReinforcedBeltConfig {
    public static final int DEFAULT_LENGTH = 160;
    public static final int MAX_LENGTH = 256;
    private static final ModConfigSpec SPEC;
    private static final ModConfigSpec.IntValue LENGTH;

    static {
        var builder = new ModConfigSpec.Builder();
        LENGTH = builder.comment("Maximum number of reinforced Mechanical Belt segments, including both ends.")
                .defineInRange("reinforcedBeltMaxLength", DEFAULT_LENGTH, 2, MAX_LENGTH);
        SPEC = builder.build();
    }

    private ReinforcedBeltConfig() {}

    public static void register(ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, SPEC, "speleonautics-pewen-industry.toml");
    }

    public static int maxLength() {
        return SPEC.isLoaded() ? LENGTH.get() : DEFAULT_LENGTH;
    }
}
