package com.speleonautics.entities;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public record HarnessEquipment(ItemStack stack, ResourceKey<Level> dimension, UUID subLevelId) {
    public static final HarnessEquipment EMPTY = new HarnessEquipment(ItemStack.EMPTY, null, null);
    public static final Codec<HarnessEquipment> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                    ItemStack.OPTIONAL_CODEC.fieldOf("stack").forGetter(HarnessEquipment::stack),
                    ResourceKey.codec(Registries.DIMENSION).optionalFieldOf("dimension")
                            .forGetter(equipment -> Optional.ofNullable(equipment.dimension())),
                    UUIDUtil.CODEC.optionalFieldOf("sub_level").forGetter(equipment -> Optional.ofNullable(equipment.subLevelId())))
            .apply(instance, (stack, dimension, id) -> new HarnessEquipment(stack,
                    dimension.orElse(null), id.orElse(null))));
    public static final StreamCodec<RegistryFriendlyByteBuf, HarnessEquipment> STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC,
            HarnessEquipment::stack,
            ResourceKey.streamCodec(Registries.DIMENSION).apply(ByteBufCodecs::optional),
            equipment -> Optional.ofNullable(equipment.dimension()),
            UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs::optional),
            equipment -> Optional.ofNullable(equipment.subLevelId()),
            (stack, dimension, id) -> new HarnessEquipment(stack, dimension.orElse(null), id.orElse(null)));

    public HarnessEquipment {
        stack = stack.copy();
        if (dimension == null || subLevelId == null) {
            dimension = null;
            subLevelId = null;
        }
    }

    public HarnessEquipment withStack(ItemStack value) {
        return new HarnessEquipment(value, this.dimension, this.subLevelId);
    }

    public HarnessEquipment withStackAndSubLevel(ItemStack stack, ResourceKey<Level> dimension, UUID id) {
        return new HarnessEquipment(stack, dimension, id);
    }

    public HarnessEquipment withSubLevel(ResourceKey<Level> dimension, UUID id) {
        return new HarnessEquipment(this.stack, dimension, id);
    }

    public HarnessEquipment withoutSubLevel() {
        return new HarnessEquipment(this.stack, null, null);
    }
}
