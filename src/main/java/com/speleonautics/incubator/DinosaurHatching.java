package com.speleonautics.incubator;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class DinosaurHatching {
    static final int CHAMBER_HEIGHT = 2;
    private static final double[][] CLUTCH_OFFSETS = {{-0.56, -0.56}, {0.56, 0.56}, {0.56, -0.56}, {-0.56, 0.56}};
    private static final double[][] OTHER_OFFSETS = {{0, 0}, {-0.55, -0.55}, {0.55, 0.55},
            {0.55, -0.55}, {-0.55, 0.55}, {-0.68, 0}, {0.68, 0}, {0, -0.68}, {0, 0.68}};

    static AABB chamber(BlockPos center) {
        return new AABB(center.getX() - 1, center.getY() + 1, center.getZ() - 1,
                center.getX() + 2, center.getY() + 1 + CHAMBER_HEIGHT, center.getZ() + 2);
    }

    static boolean hatch(ServerLevel level, BlockPos nest, BlockState egg, Species species, Direction release) {
        BlockPos pos = nest.above();
        List<TamableAnimal> babies = new ArrayList<>(Species.count(egg));
        var type = BuiltInRegistries.ENTITY_TYPE.get(species.entity);
        if (type == null) return false;
        for (int i = 0; i < Species.count(egg); i++) {
            if (!(type.create(level) instanceof TamableAnimal baby)) return false;
            baby.setAge(-24000);
            if (release == null ? !positionInChamber(level, nest, baby, babies, Species.count(egg))
                    : !positionOutside(level, nest, baby, release, false)) return false;
            babies.add(baby);
        }
        // The original routine creates the entity and sets its age without Mob#finalizeSpawn.
        // Only remove the egg once every baby has a place. Roll back a canceled entity join.
        if (level.getBlockState(pos) != egg) return false;
        for (int i = 0; i < babies.size(); i++) {
            TamableAnimal baby = babies.get(i);
            if (!level.addFreshEntity(baby)) {
                for (int added = 0; added < i; added++) babies.get(added).discard();
                return false;
            }
        }
        if (level.getBlockState(pos) != egg || !level.removeBlock(pos, false)) {
            babies.forEach(TamableAnimal::discard);
            return false;
        }
        level.playSound(null, pos, SoundEvents.TURTLE_EGG_HATCH, SoundSource.BLOCKS, 0.7F, 0.9F + level.random.nextFloat() * 0.2F);
        level.gameEvent(GameEvent.BLOCK_DESTROY, pos, GameEvent.Context.of(egg));
        GlobalPos home = release == null ? GlobalPos.of(level.dimension(), nest) : null;
        for (TamableAnimal baby : babies) {
            DinosaurImprinting.markHatched(baby, home);
            level.levelEvent(2001, pos, Block.getId(egg));
        }
        return true;
    }

    private static boolean positionInChamber(ServerLevel level, BlockPos nest, TamableAnimal baby,
            List<TamableAnimal> babies, int count) {
        var bounds = chamber(nest);
        double[][] offsets = count > 1 ? CLUTCH_OFFSETS : OTHER_OFFSETS;
        for (double[] offset : offsets) {
            baby.moveTo(nest.getX() + 0.5 + offset[0], nest.getY() + 1, nest.getZ() + 0.5 + offset[1], 0, 0);
            AABB box = baby.getBoundingBox();
            if (!contains(bounds, box) || !level.noCollision(baby, box)
                    || !level.getEntities(baby, box, entity -> !entity.isSpectator() && entity.isAlive()
                            && !(entity instanceof net.minecraft.world.entity.item.ItemEntity)).isEmpty()
                    || babies.stream().anyMatch(other -> other.getBoundingBox().intersects(box))) continue;
            return true;
        }
        return false;
    }

    static boolean positionOutside(ServerLevel level, BlockPos nest, TamableAnimal baby, Direction exit, boolean adultClearance) {
        // The multipart Atlatitan extends beyond the chamber even as a juvenile. Give it room
        // to turn in the exterior landing area and keep the adult body's clearance for evacuation.
        double width = adultClearance ? baby.getType().getWidth() : baby.getBbWidth();
        double height = adultClearance ? baby.getType().getHeight() : baby.getBbHeight();
        boolean multipart = baby.isMultipartEntity();
        for (int distance = multipart ? 4 : IncubatorStructure.WALL_OFFSET + 1; distance <= 7; distance++) {
            for (int vertical = 0; vertical <= 6; vertical++) {
                int heightOffset = vertical % 2 == 0 ? vertical / 2 : -(vertical + 1) / 2;
                BlockPos ground = nest.relative(exit, distance).above(heightOffset);
                BlockPos feet = ground.above();
                if (!level.hasChunkAt(ground) || !level.getBlockState(ground).isFaceSturdy(level, ground, Direction.UP)) continue;
                Vec3 location = Vec3.atBottomCenterOf(feet);
                double radius = Math.max(width / 2, multipart ? 2.3 : 0);
                AABB room = new AABB(location.x - radius, location.y, location.z - radius,
                        location.x + radius, location.y + Math.max(height, multipart ? 2 : 0), location.z + radius);
                if (!level.hasChunksAt(BlockPos.containing(room.minX, room.minY, room.minZ),
                        BlockPos.containing(room.maxX, room.maxY, room.maxZ))
                        || !level.getWorldBorder().isWithinBounds(room)
                        || !level.noCollision(baby, room) || level.containsAnyLiquid(room)
                        || !level.getEntities(baby, room, entity -> !entity.isSpectator() && entity.isAlive()
                                && !(entity instanceof net.minecraft.world.entity.item.ItemEntity)).isEmpty()) continue;
                baby.moveTo(location.x, location.y, location.z, exit.toYRot(), 0);
                baby.setDeltaMovement(Vec3.ZERO);
                return true;
            }
        }
        // Probes never move the entity unless a location has passed every check.
        return false;
    }

    private static boolean contains(AABB outer, AABB inner) {
        return inner.minX >= outer.minX && inner.maxX <= outer.maxX && inner.minY >= outer.minY
                && inner.maxY <= outer.maxY && inner.minZ >= outer.minZ && inner.maxZ <= outer.maxZ;
    }

    private DinosaurHatching() {}
}
