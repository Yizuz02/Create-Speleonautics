package com.speleonautics.belt.client;

import com.speleonautics.Speleonautics;
import net.createmod.catnip.render.SpriteShiftEntry;
import net.createmod.catnip.render.SpriteShifter;
import net.minecraft.resources.ResourceLocation;

public final class ReinforcedBeltSprites {
    private static final SpriteShiftEntry STRAIGHT = shift("belt", "scroll");
    private static final SpriteShiftEntry OFFSET = shift("belt_offset", "scroll");
    private static final SpriteShiftEntry DIAGONAL = shift("belt_diagonal", "diagonal_scroll");

    private ReinforcedBeltSprites() {}

    public static void register() {
        // Initialize the sprite shifts before the first atlas stitch.
    }

    public static SpriteShiftEntry get(boolean diagonal, boolean bottom) {
        return diagonal ? DIAGONAL : bottom ? OFFSET : STRAIGHT;
    }

    private static SpriteShiftEntry shift(String modelSprite, String surface) {
        return SpriteShifter.get(ResourceLocation.fromNamespaceAndPath("create", "block/" + modelSprite),
                ResourceLocation.fromNamespaceAndPath(Speleonautics.MOD_ID, "block/reinforced_belt/" + surface));
    }
}
