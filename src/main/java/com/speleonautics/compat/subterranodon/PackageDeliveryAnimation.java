package com.speleonautics.compat.subterranodon;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public record PackageDeliveryAnimation(long startedAt, ItemStack box, Vec3 from, Vec3 to) {
    public static final int DURATION = 12;
    public static final PackageDeliveryAnimation NONE = new PackageDeliveryAnimation(-DURATION, ItemStack.EMPTY, Vec3.ZERO, Vec3.ZERO);
    public static final StreamCodec<RegistryFriendlyByteBuf, PackageDeliveryAnimation> STREAM_CODEC = StreamCodec.of(
            (buffer, animation) -> {
                buffer.writeLong(animation.startedAt);
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, animation.box);
                buffer.writeVec3(animation.from);
                buffer.writeVec3(animation.to);
            },
            buffer -> new PackageDeliveryAnimation(buffer.readLong(), ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer),
                    buffer.readVec3(), buffer.readVec3()));

    static Vec3 releasePoint(LivingEntity bird) {
        return bird.position().add(0, bird.getBbHeight() * 0.28, 0);
    }

    public float elapsed(long gameTime, float partialTick) {
        return gameTime - this.startedAt + partialTick;
    }
}
