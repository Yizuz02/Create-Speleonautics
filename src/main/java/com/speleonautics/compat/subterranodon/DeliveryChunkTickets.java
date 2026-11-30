package com.speleonautics.compat.subterranodon;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

final class DeliveryChunkTickets {
    private static final TicketType<UUID> FLIGHT = TicketType.create("speleonautics:delivery_flight", UUID::compareTo, 100);
    private static final TicketType<UUID> PAYLOAD = TicketType.create("speleonautics:delivery_payload", UUID::compareTo, 700);
    private static final int FLIGHT_RADIUS = 2;
    private final ServerLevel level;
    private final UUID bird;
    private Set<ChunkPos> chunks = Set.of();
    private long refreshAt;

    DeliveryChunkTickets(ServerLevel level, UUID bird) {
        this.level = level;
        this.bird = bird;
    }

    void follow(Vec3 position, Vec3 ahead, @Nullable ChunkPos destinationAnchor) {
        Set<ChunkPos> next = new HashSet<>();
        next.add(new ChunkPos(BlockPos.containing(position)));
        next.add(new ChunkPos(BlockPos.containing(ahead)));
        if (destinationAnchor != null) {
            next.add(destinationAnchor);
        }
        long now = this.level.getGameTime();
        if (next.equals(this.chunks) && now < this.refreshAt) {
            return;
        }
        for (ChunkPos pos : next) {
            this.level.getChunkSource().addRegionTicket(FLIGHT, pos, FLIGHT_RADIUS, this.bird, true);
        }
        for (ChunkPos pos : this.chunks) {
            if (!next.contains(pos)) {
                remove(pos);
            }
        }
        this.chunks = next;
        this.refreshAt = now + 40;
    }

    void close() {
        this.chunks.forEach(this::remove);
        this.chunks = Set.of();
    }

    private void remove(ChunkPos pos) {
        this.level.getChunkSource().removeRegionTicket(FLIGHT, pos, FLIGHT_RADIUS, this.bird, true);
    }

    static void holdPayload(ServerLevel level, Vec3 position, UUID id) {
        level.getChunkSource().addRegionTicket(PAYLOAD, new ChunkPos(BlockPos.containing(position)), 2, id, true);
    }
}
