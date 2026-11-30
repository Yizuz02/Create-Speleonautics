package com.speleonautics.compat.subterranodon;

import com.simibubi.create.content.logistics.box.PackageItem;
import com.speleonautics.items.PrimordialFilter;
import com.speleonautics.items.PrimordialFilter.Mode;
import dev.ryanhcode.sable.Sable;
import java.util.Comparator;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

record FilterDelivery(Vec3 mark, @Nullable LivingEntity entity, @Nullable PackagePortDestination port, @Nullable String address,
                      Mode mode) {
    static <T> @Nullable T resolve(ServerPlayer owner, TamableAnimal bird, CompoundTag data, Set<UUID> completed,
            Function<FilterDelivery, T> prepare) {
        ServerLevel level = owner.serverLevel();
        Mode mode = PrimordialFilter.mode(data);
        return switch (mode) {
            case ENTITY -> level.getEntitiesOfClass(LivingEntity.class,
                            owner.getBoundingBox().inflate(SubterranodonEvents.RANGE),
                            target -> target != bird && !(target instanceof ServerPlayer) && target.isAlive()
                                    && !completed.contains(target.getUUID())
                                    && !(target instanceof TamableAnimal pet && pet.isOwnedBy(owner))
                                    && PrimordialFilter.matches(target, data))
                    .stream().sorted(Comparator.comparingDouble(bird::distanceToSqr))
                    .map(target -> new FilterDelivery(target.position(), target, null, null, mode))
                    .map(prepare).filter(Objects::nonNull).findFirst().orElse(null);
            case PLAYER -> {
                ServerPlayer recipient = level.getServer().getPlayerList().getPlayer(data.getUUID("player"));
                if (recipient == null || !recipient.isAlive() || recipient.level() != level || recipient.isSpectator()) {
                    yield null;
                }
                yield prepare.apply(new FilterDelivery(Sable.HELPER.projectOutOfSubLevel(level, recipient.getEyePosition()),
                        recipient, null, recipient.getGameProfile().getName(), mode));
            }
            case ADDRESS, COORDINATE -> {
                if (!data.getString("dimension").equals(level.dimension().location().toString())) {
                    yield null;
                }
                if (mode == Mode.COORDINATE) {
                    BlockPos pos = BlockPos.of(data.getLong("position"));
                    if (!level.getWorldBorder().isWithinBounds(pos)) {
                        yield null;
                    }
                    yield prepare.apply(new FilterDelivery(Vec3.atBottomCenterOf(pos.above()), null, null, null, mode));
                }
                PackagePortDestination port = PackagePortDestination.read(level, data);
                var location = port == null ? null : port.locate(level);
                if (location == null || !level.getWorldBorder().isWithinBounds(BlockPos.containing(location.mark()))) {
                    yield null;
                }
                yield prepare.apply(new FilterDelivery(location.mark(), null, port, data.getString("address"), mode));
            }
        };
    }

    int payloadSlot(SubterranodonCargo cargo) {
        for (int slot = SubterranodonCargo.FIRST_PAYLOAD; slot < SubterranodonCargo.FILTER; slot++) {
            ItemStack stack = cargo.getItem(slot);
            if (!SubterranodonCargo.accepts(slot, stack)) {
                continue;
            }
            if (this.mode == Mode.ADDRESS || this.mode == Mode.PLAYER) {
                if (PackageItem.isPackage(stack) && (this.mode == Mode.ADDRESS
                        ? PackageItem.matchAddress(stack, this.address)
                        : PackageItem.getAddress(stack).equalsIgnoreCase(this.address))) {
                    return slot;
                }
            } else if (this.mode == Mode.COORDINATE || !PackageItem.isPackage(stack)) {
                return slot;
            }
        }
        return -1;
    }
}
