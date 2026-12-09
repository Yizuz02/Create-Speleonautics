package com.speleonautics.compat.subterranodon;

import com.speleonautics.Speleonautics;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SubterranodonDropPayload(int mountId) implements CustomPacketPayload {
    public static final Type<SubterranodonDropPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Speleonautics.MOD_ID, "subterranodon_drop_bomb"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SubterranodonDropPayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, SubterranodonDropPayload::mountId, SubterranodonDropPayload::new);

    @Override
    public Type<SubterranodonDropPayload> type() {
        return TYPE;
    }

    public static void handle(SubterranodonDropPayload request, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer rider) || !rider.isAlive() || rider.isSpectator()
                || !(rider.getVehicle() instanceof TamableAnimal bird) || bird.getId() != request.mountId
                || !SubterranodonCargo.isSubterranodon(bird) || !bird.isAlive() || !bird.isOwnedBy(rider)
                || bird.getControllingPassenger() != rider) {
            return;
        }

        var cargo = SubterranodonCargo.of(bird);
        if (cargo.getItem(SubterranodonCargo.GOGGLES).isEmpty() || cargo.getItem(SubterranodonCargo.BARREL).isEmpty()) {
            show(rider, "equipment");
            return;
        }
        int slot = cargo.bombSlot();
        if (slot < 0) {
            show(rider, "empty");
            return;
        }

        var level = rider.serverLevel();
        var origin = bird.position().add(0, -0.65, 0);
        AABB bounds = AABB.ofSize(origin, 1, 1, 1);
        if (bird.onGround() || !level.getWorldBorder().isWithinBounds(bounds)
                || !level.noBlockCollision(bird, bounds) || FallingPayload.occupiesReleaseSpace(level, origin)) {
            show(rider, "blocked");
            return;
        }

        ItemStack bomb = cargo.getItem(slot).copyWithCount(1);
        var projectile = ProjectilePayload.of(bomb);
        boolean released = projectile != null ? projectile.release(level, origin, bomb, bird)
                : FallingPayload.spawn(level, origin, bomb, bird.getUUID(), rider, null);
        if (released) {
            cargo.removeItem(slot, 1);
        } else {
            show(rider, "failed");
        }
    }

    private static void show(ServerPlayer rider, String message) {
        rider.displayClientMessage(Component.translatable("gui.speleonautics.subterranodon.drop_bomb." + message), true);
    }
}
