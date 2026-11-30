package com.speleonautics.menu;

import com.speleonautics.Speleonautics;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record OpenTremorsaurusMenuPayload() implements CustomPacketPayload {
    public static final Type<OpenTremorsaurusMenuPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Speleonautics.MOD_ID, "open_tremorsaurus_menu"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenTremorsaurusMenuPayload> STREAM_CODEC =
            StreamCodec.unit(new OpenTremorsaurusMenuPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
