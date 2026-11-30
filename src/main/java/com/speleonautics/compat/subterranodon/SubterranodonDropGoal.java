package com.speleonautics.compat.subterranodon;

import com.simibubi.create.content.logistics.box.PackageEntity;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.content.logistics.packagePort.PackagePortBlockEntity;
import com.simibubi.create.content.logistics.packagePort.frogport.FrogportBlockEntity;
import com.speleonautics.Speleonautics;
import com.speleonautics.entities.ModAttachments;
import com.speleonautics.items.PrimordialFilter;
import com.speleonautics.items.PrimordialFilter.Mode;
import dev.ryanhcode.sable.Sable;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

final class SubterranodonDropGoal extends Goal {
    private static final double ARRIVAL_RADIUS = 1.8;
    private static final double HANDOFF_RANGE = 5.0;
    private static final int STALL_TIMEOUT = 120;
    private static final int SEARCH_TIMEOUT = 400;
    private final TamableAnimal bird;
    private final @Nullable FlightControls flight;
    private final Set<UUID> deliveredTo = new HashSet<>();
    private @Nullable Mission mission;
    private @Nullable Leg leg;
    private @Nullable DeliveryFlightPath navigation;
    private Vec3 progressOrigin = Vec3.ZERO;
    private int idleTicks;
    private double bestDistance;
    private int ticksWithoutProgress;
    private int releaseWait;
    private boolean wasSitting;
    private boolean started;

    SubterranodonDropGoal(TamableAnimal bird) {
        this.bird = bird;
        this.flight = resolveFlightControls(bird);
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    private static @Nullable FlightControls resolveFlightControls(TamableAnimal bird) {
        try {
            Class<?> type = bird.getClass();
            return new FlightControls(type.getMethod("isFlying"), type.getMethod("setFlying", boolean.class),
                    type.getMethod("setHovering", boolean.class), type.getField("landingFlag"));
        } catch (ReflectiveOperationException exception) {
            Speleonautics.LOGGER.error("[Subterranodon] Could not resolve Alex's Caves flight controls", exception);
            return null;
        }
    }

    boolean assign(ServerPlayer owner, SubterranodonCargo cargo) {
        if (this.mission != null || this.flight == null || !available() || !cargo.ready()) {
            return false;
        }
        ItemStack filter = cargo.getItem(SubterranodonCargo.FILTER).copy();
        Leg first = findLeg(owner, cargo, PrimordialFilter.read(filter));
        if (first == null) {
            return false;
        }
        this.mission = new Mission(owner, owner.serverLevel(), this.bird.position(), filter, cargo.repeats());
        this.navigation = new DeliveryFlightPath(this.mission.level(), this.bird);
        this.wasSitting = this.bird.isOrderedToSit();
        prepare(first);
        // The SitWhenOrdered goal must release MOVE before the delivery goal can start.
        this.bird.setOrderedToSit(false);
        this.bird.setInSittingPose(false);
        return true;
    }

    private @Nullable Leg findLeg(ServerPlayer owner, SubterranodonCargo cargo, CompoundTag filter) {
        return FilterDelivery.resolve(owner, this.bird, filter, this.deliveredTo, delivery -> {
            int slot = delivery.payloadSlot(cargo);
            if (slot < SubterranodonCargo.FIRST_PAYLOAD || (delivery.mode() == Mode.ENTITY
                    && owner.distanceToSqr(delivery.mark()) > SubterranodonEvents.RANGE * SubterranodonEvents.RANGE)) {
                return null;
            }
            ItemStack payload = cargo.getItem(slot).copyWithCount(1);
            return new Leg(delivery, payload, slot, ProjectilePayload.of(payload));
        });
    }

    private void prepare(Leg next) {
        this.leg = next;
        this.navigation.reset();
        resetProgress();
        Speleonautics.LOGGER.info("[Subterranodon] {} accepted {} delivery to {}",
                this.bird.getUUID(), next.delivery().mode(), next.delivery().mark());
    }

    private static double releaseHeight(ItemStack payload) {
        if (PackageItem.isPackage(payload)) {
            return 6.0;
        }
        return payload.getItem().builtInRegistryHolder().key().location().equals(SubterranodonCargo.NUCLEAR_BOMB)
                ? 72.0 : 24.0;
    }

    private boolean available() {
        return this.bird.isAlive() && this.bird.isTame() && !this.bird.isVehicle() && !this.bird.isPassenger();
    }

    @Override
    public boolean canUse() {
        return canContinueToUse();
    }

    @Override
    public boolean canContinueToUse() {
        return this.mission != null && available() && this.bird.level() == this.mission.level();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        this.bird.getNavigation().stop();
        this.bird.setTarget(null);
        this.started = setFlight(true);
        if (!this.started) {
            report("flight_controls");
            stop();
        }
    }

    private boolean setFlight(boolean enabled) {
        try {
            this.flight.landing().setBoolean(this.bird, false);
            this.flight.hover().invoke(this.bird, false);
            this.flight.fly().invoke(this.bird, enabled);
            return true;
        } catch (ReflectiveOperationException exception) {
            Speleonautics.LOGGER.error("[Subterranodon] Could not change delivery flight state", exception);
            return false;
        }
    }

    private boolean ensureFlight() {
        try {
            if ((boolean) this.flight.isFlying().invoke(this.bird)) {
                return true;
            }
            if (setFlight(true) && (boolean) this.flight.isFlying().invoke(this.bird)) {
                Speleonautics.LOGGER.info("[Subterranodon] {} resumed {} flight at {}",
                        this.bird.getUUID(), this.leg == null ? "return" : "delivery", this.bird.position());
                return true;
            }
        } catch (ReflectiveOperationException exception) {
            Speleonautics.LOGGER.error("[Subterranodon] Could not read delivery flight state", exception);
        }
        return false;
    }

    @Override
    public void tick() {
        Mission plan = this.mission;
        if (plan == null || !canContinueToUse()) {
            return;
        }
        this.bird.setTarget(null);
        Leg active = this.leg;
        if (active == null) {
            returnHome(plan);
            return;
        }
        if (!ensureFlight()) {
            report("flight_controls");
            stop();
            return;
        }
        SubterranodonCargo cargo = SubterranodonCargo.of(this.bird);
        if (!cargo.ready() || !ItemStack.isSameItemSameComponents(plan.filter(), cargo.getItem(SubterranodonCargo.FILTER))
                || !ItemStack.isSameItemSameComponents(active.payload(), cargo.getItem(active.slot()))) {
            fail("cargo");
            return;
        }
        PackagePortDestination port = active.delivery().port();
        if (port != null) {
            var location = port.locate(plan.level());
            if (location == null) {
                fail("recipient");
            } else {
                approachRecipient(plan, active, cargo, location);
            }
            return;
        }
        Vec3 target = currentMark(active.delivery());
        if (target == null) {
            fail("target");
        } else if (active.delivery().mode() == Mode.PLAYER) {
            approachRecipient(plan, active, cargo, new PackagePortDestination.Location(target, target.add(0, 3, 0), null, null));
        } else {
            approach(plan, active, cargo, target);
        }
    }

    private void approachRecipient(Mission plan, Leg active, SubterranodonCargo cargo,
            PackagePortDestination.Location location) {
        ServerLevel level = plan.level();
        Vec3 target = location.mark();
        BlockPos portPos = location.inventoryPos();
        if (!level.getWorldBorder().isWithinBounds(BlockPos.containing(target))) {
            fail("recipient");
            return;
        }
        Vec3 eyes = this.bird.getEyePosition();
        boolean recipientLoaded = active.delivery().port() == null || portPos != null;
        if (recipientLoaded && eyes.distanceToSqr(target) <= HANDOFF_RANGE * HANDOFF_RANGE && this.navigation.loaded(target)) {
            var hit = level.clip(new ClipContext(eyes, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.bird));
            if (hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(portPos)) {
                deliver(plan, active, cargo, target, portPos);
                return;
            }
        }

        Vec3 approach = location.approach();
        double height = Math.clamp(approach.y, level.getMinBuildHeight(),
                level.getMaxBuildHeight() - this.bird.getBbHeight() - 1.0);
        if (!follow(new Vec3(approach.x, height, approach.z), location.anchor())) {
            fail(recipientLoaded ? "route" : "recipient");
        }
    }

    private void approach(Mission plan, Leg active, SubterranodonCargo cargo, Vec3 target) {
        ProjectilePayload projectile = active.projectile();
        double minimum = (projectile == null ? target.y + releaseHeight(active.payload())
                : projectile.minimumReleaseY(plan.level(), target)) + 0.7;
        double top = plan.level().getMaxBuildHeight() - this.bird.getBbHeight() - 1.0;
        if (minimum > top) {
            fail("altitude");
            return;
        }

        Vec3 position = this.bird.position();
        double height = Math.min(top, Math.max(minimum + 1.5, position.y));
        Vec3 release = new Vec3(target.x, height, target.z);
        if (position.subtract(target).horizontalDistanceSqr() <= ARRIVAL_RADIUS * ARRIVAL_RADIUS && position.y >= minimum) {
            Vec3 origin = new Vec3(target.x, position.y - 0.65, target.z);
            if (!this.navigation.loaded(origin)) {
                if (!follow(release)) {
                    fail("route");
                }
            } else if (plan.level().clip(new ClipContext(origin, target.add(0, 0.35, 0),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.bird)).getType() != HitResult.Type.MISS) {
                fail("altitude");
            } else if (projectile == null && !PackageItem.isPackage(active.payload())
                    && FallingPayload.occupiesReleaseSpace(plan.level(), origin)) {
                moveTo(position);
                if (++this.releaseWait >= STALL_TIMEOUT) {
                    fail("payload");
                }
            } else {
                deliver(plan, active, cargo, origin, null);
            }
            return;
        }

        if (!follow(release)) {
            fail("route");
        }
    }

    private boolean follow(Vec3 target) {
        return follow(target, null);
    }

    private boolean follow(Vec3 target, @Nullable ChunkPos destinationAnchor) {
        DeliveryFlightPath.Step step = this.navigation.advance(target, destinationAnchor);
        if (step.state() == DeliveryFlightPath.State.BLOCKED) {
            return false;
        }
        if (step.waypoint() == null) {
            moveTo(this.bird.position());
        } else {
            moveTo(step.waypoint());
        }

        Vec3 pos = this.bird.position();
        if (pos.distanceToSqr(this.progressOrigin) >= 1.0) {
            this.progressOrigin = pos;
            this.idleTicks = 0;
        }
        double distance = pos.distanceTo(target);
        if (distance < this.bestDistance - 2.0) {
            this.bestDistance = distance;
            this.ticksWithoutProgress = 0;
        }
        int timeout = step.state() == DeliveryFlightPath.State.WAITING ? SEARCH_TIMEOUT : STALL_TIMEOUT;
        return ++this.idleTicks < timeout && ++this.ticksWithoutProgress < 520;
    }

    private void deliver(Mission plan, Leg active, SubterranodonCargo cargo, Vec3 origin, @Nullable BlockPos portPos) {
        ServerLevel level = plan.level();
        ItemStack payload = active.payload().copy();
        FilterDelivery delivery = active.delivery();
        FrogportBlockEntity frogport = null;
        boolean packageDelivery = PackageItem.isPackage(payload);
        long gameTime = level.getGameTime();
        if (packageDelivery && this.bird.getData(ModAttachments.PACKAGE_DELIVERY).elapsed(gameTime, 0)
                < PackageDeliveryAnimation.DURATION) {
            moveTo(this.bird.position());
            return;
        }
        boolean delivered;
        if (portPos != null) {
            if (!(level.getBlockEntity(portPos) instanceof PackagePortBlockEntity port) || port.isRemoved()) {
                fail("recipient");
                return;
            }
            String address = port.getFilterString();
            if (address == null || !PackageItem.matchAddress(payload, address)) {
                fail("recipient");
                return;
            }
            if (port instanceof FrogportBlockEntity frog) {
                if (frog.isAnimationInProgress() || ((FrogportCatchAnimation.Access) frog).speleonautics$getCatch() != null) {
                    moveTo(this.bird.position());
                    if (++this.releaseWait >= STALL_TIMEOUT) {
                        fail("recipient");
                    }
                    return;
                }
                frogport = frog;
            }
            // Create exposes the receiving inventory directly to its own incoming deliveries.
            // The automation capability rejects packages addressed to the port.
            delivered = ItemHandlerHelper.insertItemStacked(port.inventory, payload, false).isEmpty();
            if (!delivered) {
                fail("recipient");
                return;
            }
            Speleonautics.LOGGER.info("[Subterranodon] {} delivered Create package '{}' to port '{}' at {}",
                    this.bird.getUUID(), PackageItem.getAddress(active.payload()), address, origin);
        } else if (delivery.entity() instanceof ServerPlayer recipient) {
            String address = PackageItem.getAddress(payload);
            var inventory = recipient.getInventory();
            int slot = inventory.getSlotWithRemainingSpace(payload);
            if (slot < 0) {
                slot = inventory.getFreeSlot();
            }
            if (!address.equalsIgnoreCase(recipient.getGameProfile().getName()) || slot < 0 || !inventory.add(slot, payload)) {
                fail("recipient");
                return;
            }
            delivered = true;
            Speleonautics.LOGGER.info("[Subterranodon] {} handed Create package '{}' to player {}",
                    this.bird.getUUID(), address, recipient.getGameProfile().getName());
        } else if (packageDelivery) {
            delivered = level.addFreshEntity(PackageEntity.fromItemStack(level, origin, payload));
        } else if (active.projectile() != null) {
            delivered = active.projectile().release(level, origin, payload, this.bird);
        } else {
            delivered = FallingPayload.spawn(level, origin, payload, this.bird.getUUID(), plan.owner(), delivery.entity());
        }
        if (!delivered) {
            fail("payload");
            return;
        }

        cargo.removeItem(active.slot(), 1);
        if (packageDelivery) {
            ItemStack box = new ItemStack(active.payload().getItem());
            Vec3 from = PackageDeliveryAnimation.releasePoint(this.bird);
            boolean flyToRecipient = frogport == null && (portPos != null || delivery.mode() == Mode.PLAYER);
            this.bird.setData(ModAttachments.PACKAGE_DELIVERY,
                    new PackageDeliveryAnimation(gameTime, flyToRecipient ? box : ItemStack.EMPTY, from, origin));
            if (frogport != null) {
                FrogportCatchAnimation.play(frogport, gameTime, box, from);
            }
        }
        if (delivery.mode() == Mode.ENTITY && delivery.entity() != null) {
            this.deliveredTo.add(delivery.entity().getUUID());
        }
        if (plan.repeat() && cargo.ready() && ownerInLevel(plan)) {
            Leg next = findLeg(plan.owner(), cargo, PrimordialFilter.read(plan.filter()));
            if (next != null) {
                prepare(next);
                return;
            }
        }
        beginReturn("payload delivered");
    }

    private void returnHome(Mission plan) {
        Vec3 landing = plan.home().add(0, 0.45, 0);
        if (this.bird.distanceToSqr(landing) <= ARRIVAL_RADIUS * ARRIVAL_RADIUS) {
            Speleonautics.LOGGER.info("[Subterranodon] {} reached its dispatch point {}", this.bird.getUUID(), plan.home());
            stop();
        } else if (!ensureFlight()) {
            report("flight_controls");
            stop();
        } else if (!follow(landing)) {
            report("return");
            stop();
        }
    }

    private @Nullable Vec3 currentMark(FilterDelivery delivery) {
        var target = delivery.entity();
        if (target == null) {
            return delivery.mark();
        }
        if (!target.isAlive() || target.isRemoved() || target.level() != this.bird.level() || target.isSpectator()) {
            return null;
        }
        return target instanceof ServerPlayer
                ? Sable.HELPER.projectOutOfSubLevel(target.level(), target.getEyePosition()) : target.position();
    }

    private static boolean ownerInLevel(Mission mission) {
        return mission.owner().isAlive() && !mission.owner().isRemoved() && mission.owner().level() == mission.level();
    }

    private void moveTo(Vec3 target) {
        this.bird.getMoveControl().setWantedPosition(target.x, target.y, target.z, 1.0);
    }

    private void resetProgress() {
        this.idleTicks = 0;
        this.ticksWithoutProgress = 0;
        this.releaseWait = 0;
        this.progressOrigin = this.bird.position();
        this.bestDistance = Double.POSITIVE_INFINITY;
    }

    private void fail(String reason) {
        report(reason);
        beginReturn(reason);
    }

    private void report(String reason) {
        Mission plan = this.mission;
        if (plan != null && !plan.owner().isRemoved()) {
            plan.owner().displayClientMessage(Component.translatable("gui.speleonautics.subterranodon.delivery_failed",
                    Component.translatable("gui.speleonautics.subterranodon.failure." + reason)), false);
        }
        Speleonautics.LOGGER.info("[Subterranodon] {} could not finish its delivery: {} at {}",
                this.bird.getUUID(), reason, this.bird.position());
    }

    private void beginReturn(String result) {
        this.leg = null;
        this.navigation.reset();
        resetProgress();
        Speleonautics.LOGGER.info("[Subterranodon] {} returning to its dispatch point ({})",
                this.bird.getUUID(), result);
    }

    @Override
    public void stop() {
        if (this.navigation != null) {
            this.navigation.close();
            this.navigation = null;
        }
        if (this.started && !this.bird.isVehicle()) {
            moveTo(this.bird.position());
            setFlight(false);
        }
        if (this.wasSitting && !this.bird.isVehicle()) {
            this.bird.setOrderedToSit(true);
        }
        this.mission = null;
        this.leg = null;
        this.deliveredTo.clear();
        this.wasSitting = false;
        this.started = false;
    }

    private record Mission(ServerPlayer owner, ServerLevel level, Vec3 home, ItemStack filter, boolean repeat) {
    }

    private record Leg(FilterDelivery delivery, ItemStack payload, int slot, @Nullable ProjectilePayload projectile) {
    }

    private record FlightControls(Method isFlying, Method fly, Method hover, Field landing) {
    }
}
