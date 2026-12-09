package com.speleonautics.incubator;

import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

enum Species {
    SUBTERRANODON(4, 0.6F, 16, 8, 9, 1, "trilocaris_tail", "cooked_trilocaris_tail"),
    VALLUMRAPTOR(5, 0.6F, 16, 8, 9, 2, "dinosaur_nugget"),
    GROTTOCERATOPS(7, 0.7F, 8, 8, 10, 3, "tree_star"),
    TREMORSAURUS(8, 0.8F, 4, 10, 16, 2, "serene_salad"),
    RELICHEIRUS(9, 0.8F, 4, 14, 16, 3, "primordial_soup"),
    ATLATITAN(12, 0.9F, 1, 16, 16, 5, "serene_salad");

    private static final Species[] VALUES = values();
    final String id = name().toLowerCase(java.util.Locale.ROOT);
    final ResourceLocation egg = alex(id + "_egg");
    final ResourceLocation entity = alex(id);
    final int nutrition;
    final float saturation;
    final int stackSize;
    final int width;
    final int height;
    final int feedings;
    final List<String> foods;

    Species(int nutrition, float saturation, int stackSize, int width, int height, int feedings, String... foods) {
        this.nutrition = nutrition;
        this.saturation = saturation;
        this.stackSize = stackSize;
        this.width = width;
        this.height = height;
        this.feedings = feedings;
        this.foods = java.util.Arrays.stream(foods).map(food -> alex(food).toString()).toList();
    }

    boolean multiple() {
        return this == SUBTERRANODON || this == VALLUMRAPTOR;
    }

    boolean nativeCommands() {
        return this == SUBTERRANODON || this == VALLUMRAPTOR || this == TREMORSAURUS;
    }

    String cookedId() {
        return "cooked_" + id + "_egg";
    }

    static Species byName(String id) {
        for (Species species : VALUES) {
            if (species.id.equals(id)) return species;
        }
        return null;
    }

    static Species ofEgg(BlockState state) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        for (Species species : VALUES) {
            if (id.equals(species.egg)) return species;
        }
        return null;
    }

    static Species ofEntity(Entity entity) {
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        for (Species species : VALUES) {
            if (id.equals(species.entity)) return species;
        }
        return null;
    }

    static int count(BlockState state) {
        return state.getOptionalValue(BlockStateProperties.EGGS).orElse(1);
    }

    static ResourceLocation alex(String id) {
        return ResourceLocation.fromNamespaceAndPath("alexscaves", id);
    }
}
