package com.speleonautics.ponder;

import static com.speleonautics.ponder.DinosaurPonder.begin;
import static com.speleonautics.ponder.DinosaurPonder.caption;
import static com.speleonautics.ponder.DinosaurPonder.dinosaur;
import static com.speleonautics.ponder.DinosaurPonder.move;
import static com.speleonautics.ponder.DinosaurPonder.setFlightPose;

import com.mojang.authlib.GameProfile;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.content.logistics.packagePort.frogport.FrogportBlockEntity;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import com.speleonautics.compat.subterranodon.FrogportCatchAnimation;
import com.speleonautics.compat.subterranodon.SubterranodonCargo;
import com.speleonautics.items.ModItems;
import com.speleonautics.items.PrimordialFilter;
import com.speleonautics.items.PrimordialFilter.Mode;
import java.util.List;
import java.util.UUID;
import net.createmod.catnip.levelWrappers.WrappedClientLevel;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.EntityElement;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.instruction.TickingInstruction;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class PrimordialFilterPonder {
    static final String EQUIPMENT = "primordial_filter_equipment";
    static final String ADDRESS = "primordial_filter_address";
    static final String PLAYER = "primordial_filter_player";
    static final String ENTITY = "primordial_filter_entity";
    static final String COORDINATE = "primordial_filter_coordinate";

    private static final float EAST = -90;
    private static final int ADDRESS_SIZE = 11;
    private static final int PLAYER_SIZE = 9;
    private static final int VILLAGE_SIZE = 15;
    private static final int OFFSCREEN_MARGIN = 24;
    private static final Vec3 LAUNCH_HOME = new Vec3(3.5, 1, 5.5);
    private static final BlockPos HOUSE_ORIGIN = new BlockPos(12, 2, 7);
    private static final String WORKSHOP = "Workshop";
    private static final GameProfile RECIPIENT = new GameProfile(
            UUID.fromString("f492a0f4-2568-4ed4-ae3f-5d56482654da"), "Alex");
    private static final PlayerSkin ALEX_SKIN = new PlayerSkin(
            ResourceLocation.withDefaultNamespace("textures/entity/player/slim/alex.png"),
            null, null, null, PlayerSkin.Model.SLIM, true);

    private PrimordialFilterPonder() {}

    static void equipment(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CreateSceneBuilder(builder);
        scene.title(EQUIPMENT, "Equipping a Subterranodon for Deliveries");
        scene.configureBasePlate(2, 2, 5);
        scene.scaleSceneView(1.13F);
        scene.setSceneOffsetY(-0.35F);
        scene.showBasePlate();
        scene.idle(10);
        Vec3 perch = new Vec3(4.5, 1, 4.5);
        Vec3 head = perch.add(-0.62, 1.25, 0.25);
        Vec3 harness = perch.add(0.28, 0.73, 0);
        var bird = dinosaur(scene, "subterranodon", perch, 65);
        var goggles = item("aeronautics:aviators_goggles");
        var barrel = Items.BARREL.getDefaultInstance();

        explain(scene, 65, "Right-click a tamed adult Subterranodon with Aviator Goggles.");
        clickCue(scene, head, Pointing.LEFT, goggles, false);
        scene.idle(30);
        scene.world().modifyEntity(bird, entity -> SubterranodonCargo.of(entity)
                .setItem(SubterranodonCargo.GOGGLES, goggles.copy()));
        scene.idle(16);
        explain(scene, 58, "Equip a Barrel to carry the filter and its payloads.");
        clickCue(scene, harness, Pointing.LEFT, barrel, false);
        scene.idle(30);
        scene.world().modifyEntity(bird, entity -> SubterranodonCargo.of(entity)
                .setItem(SubterranodonCargo.BARREL, barrel.copy()));
        scene.idle(16);
        scene.rotateCameraY(-25);
        scene.idle(32);
        explain(scene, 62, "Sneak-right-click the Subterranodon to open its Barrel.");
        clickCue(scene, harness, Pointing.LEFT, ItemStack.EMPTY, true);
        scene.idle(35);
        scene.markAsFinished();
    }

    static void address(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = cutScene(builder, ADDRESS, "Address Scent · Supplying the Resin Workshop", ADDRESS_SIZE, 0.59F, -1.15F);
        var select = util.select();
        BlockPos mixer = new BlockPos(3, 4, 5);
        BlockPos packager = new BlockPos(9, 2, 5);
        BlockPos beltStart = packager.west(2).below();
        BlockPos beltEnd = beltStart.west(3);
        BlockPos port = packager.above();
        var destination = scene.world().showIndependentSectionImmediately(diorama(util, 0, ADDRESS_SIZE));
        scene.idle(10);
        scene.world().setKineticSpeed(select.position(mixer), 64);
        scene.world().setKineticSpeed(select.fromTo(mixer.north(), mixer.north().above()), -64);
        scene.world().setKineticSpeed(select.fromTo(beltEnd, beltStart), 48);
        scene.world().modifyBlockEntity(port, FrogportBlockEntity.class, frogport -> {
            frogport.addressFilter = WORKSHOP;
            frogport.acceptsPackages = true;
        });
        caption(scene, 55, "Address mode sends packages to a Frogport or Postbox.").attachKeyFrame();
        scene.overlay().showOutline(PonderPalette.OUTPUT, "workshop_port", select.position(port), 55);
        scene.idle(60);
        sample(scene, Mode.ADDRESS, Vec3.atCenterOf(port), Pointing.RIGHT,
                "Right-click the Frogport with the filter in Address mode.");

        var launch = showLaunch(scene, util, ADDRESS_SIZE, destination);
        var bird = equippedBird(scene, LAUNCH_HOME);
        var sap = item("alexscaves:pewen_sap").copyWithCount(2);
        var thatch = item("alexscaves:fern_thatch");
        var box = addressedPackage(WORKSHOP, List.of(sap, thatch));
        explain(scene, 58, "Put the sampled filter in the Barrel.");
        loadAndDispatch(scene, LAUNCH_HOME, box, "Load a package addressed to ‘Workshop’ and select Dispatch.");

        Vec3 release = Vec3.atBottomCenterOf(port).add(2.2, 0.9, -1.45);
        Vec3 approach = new Vec3(ADDRESS_SIZE + OFFSCREEN_MARGIN, 3.9, release.z);
        takeOff(scene, bird, ADDRESS_SIZE);
        cutToDestination(scene, launch, destination, bird, approach);
        fly(scene, bird, approach, release, true, 52);
        showCatch(scene, port, box, release.add(-0.18, 0.15, 0.1));
        scene.idle(FrogportCatchAnimation.EXTEND_TICKS + 1);
        fly(scene, bird, release, approach.add(0, 0.8, -1), true, 44);
        scene.world().modifyEntity(bird, Entity::discard);
        scene.world().createItemOnBeltLike(beltStart, Direction.UP, sap.copy());
        scene.idle(9);
        scene.world().createItemOnBeltLike(beltStart, Direction.UP, thatch.copy());
        scene.idle(42);
        scene.markAsFinished();
    }

    static void player(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = cutScene(builder, PLAYER, "Player Scent · Delivering to Alex", PLAYER_SIZE, 0.68F, -0.7F);
        var destination = scene.world().showIndependentSectionImmediately(diorama(util, 0, PLAYER_SIZE));
        Vec3 position = new Vec3(6.5, 1, 5.5);
        var recipient = showAlex(scene, position);
        scene.idle(12);

        caption(scene, 64, "Player mode sends packages directly to another player.").attachKeyFrame();
        scene.idle(69);
        sample(scene, Mode.PLAYER, position.add(0, 1, 0), Pointing.LEFT, "Right-click a player with the filter to record their name.");
        explain(scene, 65, "The recipient must be online and in the same dimension.");
        scene.world().modifyEntity(recipient, Entity::discard);
        var launch = showLaunch(scene, util, PLAYER_SIZE, destination);
        var bird = equippedBird(scene, LAUNCH_HOME);
        var box = addressedPackage(RECIPIENT.getName(), List.of(Items.APPLE.getDefaultInstance()));
        explain(scene, 54, "Put the sampled filter in the Barrel.");
        loadAndDispatch(scene, LAUNCH_HOME, box, "Load a package addressed to ‘Alex’ and select Dispatch.");

        Vec3 release = position.add(-0.8, 2.3, 0);
        takeOff(scene, bird, PLAYER_SIZE);
        cutToDestination(scene, launch, destination, bird, entrance(release));
        var receiver = showAlex(scene, position);
        fly(scene, bird, entrance(release), release, true, 52);
        dropItem(scene, box, release, position.add(-0.4, 1.1, 0), 17);
        scene.world().modifyEntity(receiver, entity -> ((RemotePlayer) entity).setItemInHand(InteractionHand.MAIN_HAND, box.copy()));
        scene.idle(39);
        scene.markAsFinished();
    }

    private static ElementLink<EntityElement> showAlex(CreateSceneBuilder scene, Vec3 position) {
        return scene.world().createEntity(level -> {
            var alex = new RemotePlayer(WrappedClientLevel.of(level), RECIPIENT) {
                @Override
                public void tick() {
                    // Ponder ticks this actor without advancing the normal client player animation.
                    face(this, 90);
                }

                @Override
                public PlayerSkin getSkin() {
                    return ALEX_SKIN;
                }
            };
            alex.moveTo(position.x, position.y, position.z, 90, 0);
            face(alex, 90);
            alex.setNoGravity(true);
            alex.setSilent(true);
            return alex;
        });
    }

    static void entity(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = begin(builder, ENTITY, "Entity Scent · Matching Sheep", 15, 0.52F, -0.85F);
        var select = util.select();
        scene.world().showSection(select.fromTo(6, 1, 0, 14, 3, 14), Direction.DOWN);
        Vec3 home = new Vec3(3.5, 1, 7.5);
        Vec3 samplePos = new Vec3(7.5, 1, 9.5);
        Vec3 firstPos = new Vec3(9.5, 1, 7.5);
        Vec3 secondPos = new Vec3(12.5, 1, 10.5);
        var sampleSheep = mob(scene, EntityType.SHEEP, samplePos, 155);
        explain(scene, 55, "Entity mode matches mobs by the traits you select.");
        sample(scene, Mode.ENTITY, samplePos.add(0, 0.75, 0), Pointing.LEFT,
                "Right-click a sheep with the filter. Keep Species selected.");
        scene.world().modifyEntity(sampleSheep, Entity::discard);
        var first = mob(scene, EntityType.SHEEP, firstPos, 90);
        var second = mob(scene, EntityType.SHEEP, secondPos, 135);
        scene.world().showSection(select.fromTo(0, 1, 0, 5, 3, 14), Direction.DOWN);
        var bird = equippedBird(scene, home);
        var bomb = item("alexscaves:glow_ink_bomb");
        var firstRelease = firstPos.add(0, 2.7, 0);
        var secondRelease = secondPos.add(0, 2.7, 0);

        caption(scene, 67, "With Single Drop, the Subterranodon returns after one drop.").attachKeyFrame();
        scene.idle(72);
        loadAndDispatch(scene, home, bomb, "Load the filter and a Glow Ink Bomb. Select Dispatch.");
        fly(scene, bird, home, firstRelease, true, 35);
        inkDrop(scene, first, firstPos, firstRelease, bomb);
        fly(scene, bird, firstRelease, home, false, 37);
        scene.world().modifyEntity(first, sheep -> sheep.setGlowingTag(false));

        caption(scene, 69, "Repeat Drops visits other matching mobs, one drop each.").attachKeyFrame();
        scene.idle(74);
        loadAndDispatch(scene, home, bomb.copyWithCount(2), "Load two Glow Ink Bombs and dispatch again.");
        fly(scene, bird, home, firstRelease, true, 35);
        inkDrop(scene, first, firstPos, firstRelease, bomb);
        fly(scene, bird, firstRelease, secondRelease, true, 24);
        inkDrop(scene, second, secondPos, secondRelease, bomb);
        caption(scene, 67, "It returns when there are no more payloads or targets.");
        scene.idle(22);
        fly(scene, bird, secondRelease, home, false, 45);
        scene.idle(7);
        scene.markAsFinished();
    }

    static void coordinate(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = cutScene(builder, COORDINATE, "Coordinate Scent · Dropping TNT", VILLAGE_SIZE, 0.40F, -2.8F);
        var select = util.select();
        BlockPos marker = new BlockPos(7, 2, 6);
        BlockPos tntBlock = marker.above(4);
        Vec3 landing = Vec3.atBottomCenterOf(marker.above());
        Vec3 resident = new Vec3(9.5, 2, 5.6);
        scene.addInstruction(ponder -> VanillaVillagePonder.placeHouse(ponder.getWorld(), HOUSE_ORIGIN));
        var destination = scene.world().showIndependentSectionImmediately(
                diorama(util, 0, VILLAGE_SIZE).substract(select.position(tntBlock)));
        var previewVillager = mob(scene, EntityType.VILLAGER, resident, 102);
        scene.idle(12);

        scene.overlay().showOutline(PonderPalette.OUTPUT, "village_drop_point", select.position(marker), 64);
        caption(scene, 64, "Coordinate mode sends payloads to a fixed spot.").attachKeyFrame();
        scene.idle(69);
        sample(scene, Mode.COORDINATE, Vec3.atCenterOf(marker), Pointing.LEFT,
                "Right-click a block with the filter to mark the drop point.");
        scene.world().modifyEntity(previewVillager, Entity::discard);
        var launch = showLaunch(scene, util, VILLAGE_SIZE, destination);
        var bird = equippedBird(scene, LAUNCH_HOME);
        loadAndDispatch(scene, LAUNCH_HOME, Items.TNT.getDefaultInstance(), "Load TNT and the sampled filter. Select Dispatch.");

        Vec3 release = Vec3.atBottomCenterOf(tntBlock);
        Vec3 birdRelease = release.add(0, 0.85, 0);
        Vec3 climb = birdRelease.add(1.65, 0.25, -1.3);
        takeOff(scene, bird, VILLAGE_SIZE);
        cutToDestination(scene, launch, destination, bird, entrance(birdRelease));
        var villager = mob(scene, EntityType.VILLAGER, resident, 102);
        fly(scene, bird, entrance(birdRelease), birdRelease, true, 55);
        var falling = scene.world().showIndependentSectionImmediately(select.position(tntBlock));
        scene.world().moveSection(falling, landing.subtract(release), 18);
        startFlight(scene, bird, birdRelease, climb, 27);
        scene.idle(19);
        scene.addInstruction(ponder -> ponder.runWith(falling, section -> section.setVisible(false)));
        var primed = scene.world().createEntity(level -> {
            var tnt = new PrimedTnt(EntityType.TNT, level);
            tnt.setPos(landing);
            tnt.setNoGravity(true);
            tnt.setFuse(39);
            return tnt;
        });
        caption(scene, 54, "TNT primes on impact.");
        scene.world().modifyEntity(villager, entity -> face((LivingEntity) entity, -170));
        move(scene, villager, resident, resident.add(0.25, 0, -1.5), 17);
        scene.idle(30);
        scene.world().modifyEntity(primed, Entity::discard);
        scene.effects().emitParticles(landing.add(0, 0.4, 0),
                scene.effects().simpleParticleEmitter(ParticleTypes.EXPLOSION_EMITTER, Vec3.ZERO), 1, 1);
        scene.world().setBlocks(villageBlast(util, marker), Blocks.AIR.defaultBlockState(), true);
        scene.idle(34);
        explain(scene, 60, "The Barrel can also carry other payload items and blocks.");
        caption(scene, 65, "Some payloads need more room to fall.");
        scene.idle(25);
        fly(scene, bird, climb, new Vec3(VILLAGE_SIZE + OFFSCREEN_MARGIN, climb.y, climb.z), true, 52);
        scene.world().modifyEntity(bird, Entity::discard);
        scene.markAsFinished();
    }

    private static Selection villageBlast(SceneBuildingUtil util, BlockPos marker) {
        var select = util.select();
        var crater = select.fromTo(marker.below().west(), marker.below().east())
                .add(select.position(marker.below().north()))
                .add(select.position(marker.below().south()));
        var corner = HOUSE_ORIGIN.offset(-5, 0, 1);
        return crater.add(select.position(marker))
                .add(select.fromTo(corner, corner.above()))
                .add(select.position(corner.east().above()));
    }

    private static void explain(CreateSceneBuilder scene, int ticks, String text) {
        caption(scene, ticks, text);
        scene.idle(ticks + 5);
    }

    private static void clickCue(CreateSceneBuilder scene, Vec3 target, Pointing direction, ItemStack stack,
            boolean sneaking) {
        var cue = scene.overlay().showControls(target, direction, 25).withItem(stack).rightClick();
        if (sneaking) cue.whileSneaking();
    }

    private static void sample(CreateSceneBuilder scene, Mode mode, Vec3 target, Pointing direction, String text) {
        caption(scene, 68, text).attachKeyFrame();
        scene.idle(73);
        var filter = ModItems.PRIMORDIAL_FILTER.get().getDefaultInstance();
        PrimordialFilter.write(filter, PrimordialFilter.blank(mode));
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.INPUT, "scent_sample",
                AABB.ofSize(target, 0.9, 0.9, 0.9), 25);
        clickCue(scene, target, direction, filter, false);
        scene.idle(32);
    }

    private static void loadAndDispatch(CreateSceneBuilder scene, Vec3 home, ItemStack payload, String text) {
        explain(scene, 65, text);
        scene.overlay().showControls(home.add(0.2, 0.8, 0), Pointing.LEFT, 25).withItem(payload);
        scene.idle(32);
    }

    private static ItemStack item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)).getDefaultInstance();
    }

    private static ItemStack addressedPackage(String address, List<ItemStack> contents) {
        var box = item("create:cardboard_package_12x10");
        box.set(AllDataComponents.PACKAGE_CONTENTS, ItemContainerContents.fromItems(contents));
        PackageItem.addAddress(box, address);
        return box;
    }

    private static void equipCargo(Entity entity, ItemStack goggles, ItemStack barrel) {
        var cargo = SubterranodonCargo.of(entity);
        cargo.setItem(SubterranodonCargo.BARREL, barrel.copy());
        cargo.setItem(SubterranodonCargo.GOGGLES, goggles.copy());
    }

    private static CreateSceneBuilder cutScene(SceneBuilder builder, String id, String title, int size, float scale,
            float offset) {
        var scene = new CreateSceneBuilder(builder);
        scene.title(id, title);
        scene.configureBasePlate(0, 0, size);
        scene.scaleSceneView(scale);
        scene.setSceneOffsetY(offset);
        return scene;
    }

    private static Selection diorama(SceneBuildingUtil util, int x, int size) {
        return util.select().fromTo(x, 0, 0, x + size - 1, 8, size - 1);
    }

    private static ElementLink<WorldSectionElement> showLaunch(CreateSceneBuilder scene, SceneBuildingUtil util,
            int size, ElementLink<WorldSectionElement> destination) {
        // Both sets use the same camera frame. Their blocks occupy disjoint positions in the schematic.
        int offset = size + 1;
        var launch = scene.world().showIndependentSectionImmediately(diorama(util, offset, size));
        scene.addInstruction(ponder -> {
            ponder.runWith(destination, section -> section.setVisible(false));
            ponder.runWith(launch, section -> section.setAnimatedOffset(new Vec3(-offset, 0, 0), true));
        });
        scene.idle(9);
        return launch;
    }

    private static ElementLink<EntityElement> equippedBird(CreateSceneBuilder scene, Vec3 at) {
        var bird = dinosaur(scene, "subterranodon", at, EAST);
        var goggles = item("aeronautics:aviators_goggles");
        var barrel = Items.BARREL.getDefaultInstance();
        scene.world().modifyEntity(bird, entity -> equipCargo(entity, goggles, barrel));
        return bird;
    }

    private static Vec3 entrance(Vec3 destination) {
        return new Vec3(-OFFSCREEN_MARGIN, Math.max(3.1, destination.y - 0.5), destination.z);
    }

    private static void takeOff(CreateSceneBuilder scene, ElementLink<EntityElement> bird, int size) {
        fly(scene, bird, LAUNCH_HOME, new Vec3(size + OFFSCREEN_MARGIN, 3.1, LAUNCH_HOME.z), true, 55);
    }

    private static void cutToDestination(CreateSceneBuilder scene, ElementLink<WorldSectionElement> launch,
            ElementLink<WorldSectionElement> destination, ElementLink<EntityElement> bird, Vec3 approach) {
        scene.addInstruction(ponder -> {
            ponder.runWith(launch, section -> section.setVisible(false));
            ponder.runWith(destination, section -> section.setVisible(true));
        });
        scene.world().modifyEntity(bird, entity -> {
            entity.setPos(approach);
            entity.setOldPosAndRot();
        });
    }

    private static void fly(CreateSceneBuilder scene, ElementLink<EntityElement> bird, Vec3 start, Vec3 end,
            boolean keepFlying, int ticks) {
        startFlight(scene, bird, start, end, ticks);
        scene.idle(ticks + 1);
        if (!keepFlying) {
            scene.world().modifyEntity(bird, entity -> {
                setFlightPose(entity, false);
                face((LivingEntity) entity, EAST);
            });
        }
    }

    private static void startFlight(CreateSceneBuilder scene, ElementLink<EntityElement> bird, Vec3 start, Vec3 end, int ticks) {
        float heading = (float) (Mth.atan2(start.x - end.x, end.z - start.z) * Mth.RAD_TO_DEG);
        scene.world().modifyEntity(bird, entity -> setFlightPose(entity, true));
        scene.addInstruction(new TickingInstruction(false, ticks) {
            @Override
            public void tick(PonderScene ponder) {
                super.tick(ponder);
                float progress = (float) (totalTicks - remainingTicks) / totalTicks;
                double eased = progress * progress * (3 - 2 * progress);
                ponder.resolveOptional(bird).ifPresent(element -> element.ifPresent(entity -> {
                    var flyer = (LivingEntity) entity;
                    float yaw = Mth.rotLerp(Math.min(1, progress * 2), flyer.getYRot(), heading);
                    face(flyer, yaw);
                    flyer.setPos(start.lerp(end, eased));
                    flyer.setDeltaMovement(Vec3.ZERO);
                }));
            }
        });
    }

    private static void face(LivingEntity actor, float yaw) {
        actor.setYRot(yaw);
        actor.setXRot(0);
        actor.yRotO = yaw;
        actor.xRotO = 0;
        actor.setYBodyRot(yaw);
        actor.yBodyRotO = yaw;
        actor.setYHeadRot(yaw);
        actor.yHeadRotO = yaw;
    }

    private static ElementLink<EntityElement> mob(CreateSceneBuilder scene, EntityType<? extends Mob> type, Vec3 at, float yaw) {
        return scene.world().createEntity(level -> {
            var mob = type.create(level);
            if (mob == null) return null;
            mob.moveTo(at.x, at.y, at.z, yaw, 0);
            face(mob, yaw);
            mob.setNoAi(true);
            mob.setNoGravity(true);
            mob.setSilent(true);
            return mob;
        });
    }

    private static void dropItem(CreateSceneBuilder scene, ItemStack stack, Vec3 release, Vec3 target, int ticks) {
        var drop = scene.world().createItemEntity(release, Vec3.ZERO, stack);
        scene.world().modifyEntity(drop, entity -> entity.setNoGravity(true));
        move(scene, drop, release, target, ticks);
        scene.idle(ticks + 1);
        scene.world().modifyEntity(drop, Entity::discard);
    }

    private static void inkDrop(CreateSceneBuilder scene, ElementLink<EntityElement> sheep, Vec3 at, Vec3 release,
            ItemStack bomb) {
        Vec3 impact = at.add(0, 0.65, 0);
        dropItem(scene, bomb, release, impact, 14);
        scene.world().modifyEntity(sheep, entity -> entity.setGlowingTag(true));
        var shards = new ItemParticleOption(ParticleTypes.ITEM, bomb);
        scene.effects().emitParticles(impact, (level, x, y, z) -> {
            for (int i = 0; i < 8; i++) {
                double angle = i * Math.PI / 4;
                double dx = Math.cos(angle);
                double dz = Math.sin(angle);
                level.addParticle(shards, x, y, z, dx * 0.12, 0.16, dz * 0.12);
                level.addParticle(ParticleTypes.GLOW_SQUID_INK, x + dx * 0.18, y, z + dz * 0.18,
                        dx * 0.24, 0.07, dz * 0.24);
            }
        }, 1, 1);
        scene.effects().emitParticles(impact, scene.effects().particleEmitterWithinBlockSpace(
                ParticleTypes.GLOW, new Vec3(0, 0.03, 0)), 2, 12);
        scene.idle(16);
    }

    private static void showCatch(CreateSceneBuilder scene, BlockPos receiver, ItemStack box, Vec3 release) {
        scene.addInstruction(new TickingInstruction(false, FrogportCatchAnimation.DURATION + 1) {
            @Override
            public void tick(PonderScene ponder) {
                super.tick(ponder);
                var world = ponder.getWorld();
                if (!(world.getBlockEntity(receiver) instanceof FrogportCatchAnimation.Access animation)) return;
                int elapsed = totalTicks - remainingTicks - 1;
                animation.speleonautics$setCatch(remainingTicks == 0 ? null
                        : new FrogportCatchAnimation(world.getGameTime() - elapsed, box, release));
            }
        });
    }
}
