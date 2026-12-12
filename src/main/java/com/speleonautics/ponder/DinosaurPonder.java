package com.speleonautics.ponder;

import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import com.speleonautics.compat.harness.HarnessTorsoPose;
import com.speleonautics.entities.HarnessEquipmentAccess;
import com.speleonautics.entities.ModAttachments;
import com.speleonautics.items.ModItems;
import com.speleonautics.items.ThrusterHarnessItem;
import java.util.List;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.EntityElement;
import net.createmod.ponder.api.element.TextElementBuilder;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.instruction.TickingInstruction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;

final class DinosaurPonder {
    static final String TREMORSAURUS = "tremorsaurus_harness";
    static final String THRUSTERS = "twin_thruster_harness";

    private static final Vec3 DISPLAY_CUE = new Vec3(2, 2.3, 8);
    private static final Vec3 DEPARTURE = new Vec3(2.5, 1, 4.5);
    private static final float EAST = -90;
    private static final int CAMERA_TURN = 34;
    private static final int CUE_TICKS = 25;

    private DinosaurPonder() {}

    static void tremorsaurusHarness(SceneBuilder builder, SceneBuildingUtil util) {
        Vec3 start = new Vec3(3.5, 1, 4.5);
        Vec3 travel = new Vec3(2, 0, 0);
        BlockPos deckCenter = new BlockPos(3, 4, 4);
        Vec3 deckOffset = tremorsaurusDeckOffset(start, EAST, deckCenter);
        var scene = begin(builder, TREMORSAURUS, "Carrying a Build on a Tremorsaurus", 0.65F);
        var dinosaur = dinosaur(scene, "tremorsaurus", start, EAST);
        var harness = ModItems.TREMORSAURUS_HARNESS.get().getDefaultInstance();

        caption(scene, 65, "Fit the harness on a tamed adult Tremorsaurus.").attachKeyFrame();
        scene.idle(70);
        itemCue(scene, DISPLAY_CUE, harness, false);
        scene.idle(12);
        scene.world().modifyEntity(dinosaur, entity -> HarnessEquipmentAccess.set(entity, harness));
        var deck = util.select().fromTo(deckCenter.offset(-1, 0, -1), deckCenter.offset(1, 0, 1))
                .substract(util.select().position(deckCenter.east()));
        var platform = scene.world().showIndependentSection(deck, Direction.UP);
        scene.world().moveSection(platform, deckOffset, 0);
        scene.idle(23);
        caption(scene, 60, "The harness unfolds into a platform.");
        scene.idle(70);
        scene.rotateCameraY(-70);
        scene.idle(CAMERA_TURN);

        BlockPos cargo = deckCenter.above();
        var cargoSelection = util.select().position(cargo);
        scene.world().showSectionAndMerge(cargoSelection, Direction.UP, platform);
        caption(scene, 75, "Build on the Harness Panels to carry your blocks.")
                .attachKeyFrame();
        scene.idle(25);
        move(scene, dinosaur, start, start.add(travel), 35, List.of(platform), deckOffset);
        scene.idle(65);
        caption(scene, 65, "Take the harness off through the dinosaur’s equipment menu.");
        scene.idle(68);
        scene.markAsFinished();
    }

    static Vec3 tremorsaurusDeckOffset(Vec3 feet, float yaw, BlockPos deckCenter) {
        return HarnessTorsoPose.STANDING.deck(feet, yaw, 1).origin()
                .subtract(Vec3.atBottomCenterOf(deckCenter.above()));
    }

    static void thrusterHarness(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = begin(builder, THRUSTERS, "Flying with the Twin-Thruster Harness", 0.71F);
        var harness = fillThrusterHarness(scene, util);

        var bird = dinosaur(scene, "subterranodon", DEPARTURE, EAST);
        caption(scene, 65, "Fit it on a tamed adult Subterranodon.");
        scene.idle(70);
        itemCue(scene, DISPLAY_CUE, harness, false);
        scene.idle(CUE_TICKS + 5);
        scene.world().modifyEntity(bird, entity -> entity.setData(ModAttachments.THRUSTER_HARNESS, harness.copy()));
        scene.idle(14);
        scene.rotateCameraY(-55);
        scene.idle(CAMERA_TURN);

        caption(scene, 60, "Hold Jump while riding to climb.").attachKeyFrame();
        scene.idle(23);
        Vec3 above = DEPARTURE.add(0, 2, 0);
        scene.world().modifyEntity(bird, entity -> setFlightPose(entity, true));
        scene.effects().emitParticles(DEPARTURE.add(0, 0.7, 0),
                scene.effects().simpleParticleEmitter(ParticleTypes.CLOUD, new Vec3(0, -0.06, 0)), 2, 16);
        move(scene, bird, DEPARTURE, above, 26);
        scene.idle(42);
        caption(scene, 63, "Hold Thruster Boost while flying forward for extra thrust.");
        scene.idle(25);
        scene.effects().emitParticles(above.add(-0.7, 0.65, 0),
                scene.effects().simpleParticleEmitter(ParticleTypes.CLOUD, new Vec3(-0.08, 0, 0)), 2, 12);
        move(scene, bird, above, above.add(4, 0, 0), 23);
        scene.idle(44);
        caption(scene, 57, "Check the fuel gauge while riding.");
        scene.idle(62);
        scene.markAsFinished();
    }

    private static ItemStack fillThrusterHarness(CreateSceneBuilder scene, SceneBuildingUtil util) {
        var select = util.select();
        BlockPos tank = new BlockPos(5, 1, 1);
        BlockPos pump = tank.south(2);
        BlockPos harness = pump.south(2);
        BlockPos pumpCog = pump.west();
        BlockPos driveShaft = pumpCog.west().north(2);
        var fluidLine = select.fromTo(tank, harness.north());
        var driveLine = select.fromTo(driveShaft, pumpCog.west());
        var harnessSection = select.position(harness);
        var drivenCog = select.position(pumpCog);
        var drive = driveLine.add(drivenCog);
        var poweredPump = driveLine.add(select.position(pump));
        var emptyHarness = ModItems.THRUSTER_HARNESS.get().getDefaultInstance();
        int capacity = ThrusterHarnessItem.CAPACITY;
        var fullTank = new FluidStack(Fluids.LAVA, capacity);
        Vec3 harnessTop = util.vector().topOf(harness);

        scene.world().modifyBlockEntity(tank, FluidTankBlockEntity.class,
                blockEntity -> blockEntity.getTankInventory().setFluid(fullTank.copy()));
        scene.world().showSection(fluidLine, Direction.NORTH);
        scene.idle(8);
        scene.world().showSection(harnessSection, Direction.DOWN);
        caption(scene, 60, "Place the harness and connect it to a fuel tank with pipes.").attachKeyFrame();
        scene.idle(65);

        scene.world().showSection(drive, Direction.WEST);
        scene.overlay().showText(65)
                .text("Drive the Mechanical Pump with a shaft and cogwheels. Point its arrow toward the harness.")
                .pointAt(util.vector().topOf(pumpCog)).attachKeyFrame();
        scene.idle(68);
        scene.world().setKineticSpeed(poweredPump, 64);
        scene.world().setKineticSpeed(drivenCog, -64);
        scene.effects().rotationDirectionIndicator(pumpCog);
        scene.world().propagatePipeChange(pump);

        // Script the readout and endpoints together so each Ponder replay reaches full capacity.
        for (int step = 0; step <= 4; step++) {
            int amount = capacity * step / 4;
            var filledHarness = ThrusterHarnessItem.withFuel(emptyHarness, fullTank.copyWithAmount(amount));
            scene.world().modifyBlockEntity(tank, FluidTankBlockEntity.class,
                    blockEntity -> blockEntity.getTankInventory().setFluid(fullTank.copyWithAmount(capacity - amount)));
            scene.world().modifyBlockEntity(harness, BlockEntity.class,
                    blockEntity -> blockEntity.applyComponentsFromItemStack(filledHarness));
            scene.overlay().showText(23).colored(PonderPalette.OUTPUT).pointAt(harnessTop)
                    .text("Lava in harness: %s / %s mB", amount, capacity);
            scene.idle(24);
        }
        scene.world().setKineticSpeed(poweredPump, 0);
        scene.world().setKineticSpeed(drivenCog, 0);
        scene.world().propagatePipeChange(pump);

        caption(scene, 75, "The harness accepts liquid fuels recognized by Create Thrusters. Lava works by default.")
                .attachKeyFrame();
        scene.idle(80);
        caption(scene, 80, "Diesel, biodiesel, and gasoline from Create Diesel Generators also work when available and enabled.");
        scene.idle(85);
        caption(scene, 52, "Pick up the filled harness with an empty hand.");
        scene.overlay().showControls(harnessTop, Pointing.DOWN, CUE_TICKS).rightClick();
        scene.idle(CUE_TICKS);
        scene.world().hideSection(harnessSection, Direction.UP);
        scene.idle(30);
        scene.world().hideSection(fluidLine.add(drive), Direction.UP);
        scene.idle(18);
        return ThrusterHarnessItem.withFuel(emptyHarness, fullTank);
    }

    private static CreateSceneBuilder begin(SceneBuilder builder, String id, String title, float scale) {
        return begin(builder, id, title, 9, scale, -0.7F);
    }

    static CreateSceneBuilder begin(SceneBuilder builder, String id, String title, int size, float scale, float offset) {
        var scene = new CreateSceneBuilder(builder);
        scene.title(id, title);
        scene.configureBasePlate(0, 0, size);
        scene.scaleSceneView(scale);
        scene.setSceneOffsetY(offset);
        scene.showBasePlate();
        scene.idle(10);
        return scene;
    }

    static TextElementBuilder caption(SceneBuilder scene, int ticks, String text) {
        return scene.overlay().showText(ticks).independent(20).text(text);
    }

    static void itemCue(SceneBuilder scene, Vec3 at, ItemStack stack, boolean sneaking) {
        var cue = scene.overlay().showControls(at, Pointing.LEFT, CUE_TICKS).withItem(stack).rightClick();
        if (sneaking) cue.whileSneaking();
    }

    static ElementLink<EntityElement> dinosaur(SceneBuilder scene, String species, Vec3 at, float yaw) {
        var id = ResourceLocation.fromNamespaceAndPath("alexscaves", species);
        return scene.world().createEntity(level -> {
            Entity entity = BuiltInRegistries.ENTITY_TYPE.get(id).create(level);
            if (entity == null) return null;
            if (entity instanceof TamableAnimal dinosaur) {
                dinosaur.setAge(0);
                dinosaur.setTame(true, false);
                dinosaur.setNoAi(true);
                dinosaur.setYBodyRot(yaw);
                dinosaur.setYHeadRot(yaw);
            }
            entity.moveTo(at.x, at.y, at.z, yaw, 0);
            entity.setNoGravity(true);
            entity.setSilent(true);
            return entity;
        });
    }

    static void setFlightPose(Entity entity, boolean flying) {
        // Alex's Caves Neo reads the bird's wing pose from its Flying flag.
        CompoundTag pose = entity.saveWithoutId(new CompoundTag());
        pose.putBoolean("Flying", flying);
        entity.load(pose);
    }

    static void move(SceneBuilder scene, ElementLink<EntityElement> link, Vec3 start, Vec3 end, int ticks) {
        move(scene, link, start, end, ticks, List.of(), Vec3.ZERO);
    }

    static void move(SceneBuilder scene, ElementLink<EntityElement> link, Vec3 start, Vec3 end, int ticks,
            List<ElementLink<WorldSectionElement>> sections, Vec3 initialOffset) {
        scene.addInstruction(new TickingInstruction(false, ticks) {
            @Override
            public void tick(PonderScene ponder) {
                super.tick(ponder);
                double t = (double) (totalTicks - remainingTicks) / totalTicks;
                Vec3 position = start.lerp(end, t * t * (3 - 2 * t));
                Vec3 offset = initialOffset.add(position.subtract(start));
                for (var section : sections) {
                    ponder.resolveOptional(section).ifPresent(element -> element.setAnimatedOffset(offset, false));
                }
                ponder.resolveOptional(link).ifPresent(element -> element.ifPresent(entity -> {
                    entity.setOldPosAndRot();
                    entity.setPos(position);
                    entity.setDeltaMovement(Vec3.ZERO);
                }));
            }
        });
    }
}
