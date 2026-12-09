package com.speleonautics.blocks;

import java.util.Locale;

public enum Cave {
    MAGNETIC_CAVES,
    PRIMORDIAL_CAVES,
    TOXIC_CAVES,
    ABYSSAL_CHASM,
    FORLORN_HOLLOWS,
    CANDY_CAVITY;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
