package com.speleonautics.menu;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

public final class HarnessIdentity {
    public static final ResourceLocation TREMORSAURUS =
            ResourceLocation.fromNamespaceAndPath("alexscaves", "tremorsaurus");

    private HarnessIdentity() {
    }

    public static boolean isTremorsaurus(Entity entity) {
        return entity.getType().builtInRegistryHolder().key().location().equals(TREMORSAURUS);
    }
}
