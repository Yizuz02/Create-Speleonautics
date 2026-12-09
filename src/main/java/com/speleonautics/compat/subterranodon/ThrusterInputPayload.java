package com.speleonautics.compat.subterranodon;

import com.speleonautics.Speleonautics;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record ThrusterInputPayload(int mountId, boolean ascend, boolean boost) implements CustomPacketPayload {
    public static final Type<ThrusterInputPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Speleonautics.MOD_ID, "thruster_input"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ThrusterInputPayload> STREAM_CODEC = StreamCodec.of(
            (buffer, input) -> {
                buffer.writeVarInt(input.mountId);
                buffer.writeBoolean(input.ascend);
                buffer.writeBoolean(input.boost);
            },
            buffer -> new ThrusterInputPayload(buffer.readVarInt(), buffer.readBoolean(), buffer.readBoolean()));

    public static void handle(ThrusterInputPayload input, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer rider) {
            var bird = ThrusterFlight.equippedMount(rider);
            if (bird != null && bird.getId() == input.mountId) {
                ThrusterFlight.setControls(bird, rider, input.ascend, input.boost);
            }
        }
    }

    @Override
    public Type<ThrusterInputPayload> type() {
        return TYPE;
    }
}
