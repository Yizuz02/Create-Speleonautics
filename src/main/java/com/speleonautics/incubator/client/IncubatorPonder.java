package com.speleonautics.incubator.client;

import static com.speleonautics.incubator.IncubatorPanelBlock.ACCESS;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.EGGS;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HATCH;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN;

import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import com.speleonautics.incubator.HumidityFanBlockEntity;
import com.speleonautics.incubator.IncubatorContent;
import com.speleonautics.incubator.RotatingNestBlockEntity;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.TextElementBuilder;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;

public final class IncubatorPonder {
    public static final String SCENE_ID = "mechanical_incubator";
    private static final BlockPos NEST = new BlockPos(4, 3, 4);
    private static final BlockPos EGG = NEST.above();
    private static final BlockPos FAN = new BlockPos(4, 4, 2);
    private static final BlockPos DOOR = new BlockPos(4, 4, 6);
    private static final BlockPos TANK = new BlockPos(1, 3, 2);
    private static final BlockPos ELBOW = FAN.below();
    private static final BlockPos NEST_INPUT = new BlockPos(4, 1, 8);
    private static final BlockPos PUMP = new BlockPos(3, 3, 2);
    private static final BlockPos PUMP_INPUT = new BlockPos(8, 2, 2);
    // The default Ponder camera sees the north and west walls. Turn around the west side to face the south door.
    private static final float TURN_TO_DOOR = -110;
    private static final int CAMERA_TURN_TICKS = 35;
    private static final int SECTION_REVEAL_TICKS = 20;
    private static final int ITEM_CUE_TICKS = 32;

    private IncubatorPonder() {}

    public static void incubation(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CreateSceneBuilder(builder);
        var select = util.select();
        Selection doors = select.fromTo(DOOR, DOOR.above());
        Selection roof = select.fromTo(3, 6, 3, 5, 6, 5);
        BlockState egg = BuiltInRegistries.BLOCK.get(alex("subterranodon_egg")).defaultBlockState()
                .setValue(EGGS, 1).setValue(HATCH, 0);

        scene.title(SCENE_ID, "Hatching Eggs in the Mechanical Incubator");
        scene.configureBasePlate(0, 0, 9);
        scene.scaleSceneView(0.68F);
        scene.setSceneOffsetY(-1.0F);
        scene.showBasePlate();
        scene.idle(10);

        buildChamber(scene, util, doors, roof);
        connectSupplies(scene, util);
        incubateEgg(scene, util, doors, roof, egg);
        hatchAndImprint(scene, util, doors);
        cookEgg(scene, util, doors, egg);
        scene.markAsFinished();
    }

    private static void buildChamber(CreateSceneBuilder scene, SceneBuildingUtil util, Selection doors, Selection roof) {
        var select = util.select();
        scene.world().showSection(select.fromTo(3, 3, 3, 5, 3, 5), Direction.DOWN);
        caption(scene, 65, util.vector().topOf(NEST), "Build a 3 × 3 floor around the Rotating Nest.")
                .attachKeyFrame();
        scene.idle(70);

        var walls = select.fromTo(3, 4, 2, 5, 5, 2).add(southWall(util))
                .add(westWall(util)).add(select.fromTo(6, 4, 3, 6, 5, 5));
        scene.world().showSection(walls.substract(select.position(FAN)), Direction.DOWN);
        var wallFace = util.vector().blockSurface(FAN.west(), Direction.NORTH);
        caption(scene, 75, wallFace,
                "Build four walls, each three panels wide and two high.");
        scene.idle(75);
        caption(scene, 55, wallFace,
                "Set the glass flush with the edges of the Insulated Casings.");
        scene.idle(60);

        scene.world().showSection(select.position(FAN), Direction.NORTH);
        caption(scene, 60, Vec3.atCenterOf(FAN), "Fit the Humidity Fan in a wall slot with its blades facing in.");
        scene.idle(65);

        scene.rotateCameraY(TURN_TO_DOOR);
        scene.idle(CAMERA_TURN_TICKS);
        var latch = util.vector().blockSurface(DOOR, Direction.SOUTH);
        scene.overlay().showOutline(PonderPalette.OUTPUT, "access_door", doors, 95);
        showItemCue(scene, "create:wrench");
        // The schematic starts with plain panes. Ponder keeps block entities for same-block state changes.
        scene.world().modifyBlocks(doors, state -> state.setValue(ACCESS, true), false);
        caption(scene, 65, latch, "Wrench the two stacked panels to make a full-height door.");
        scene.idle(70);
        scene.world().showSection(roof, Direction.DOWN);
        caption(scene, 45, Vec3.atCenterOf(NEST.above(3)), "Finish the chamber with a 3 × 3 casing roof.");
        scene.idle(50);
    }

    private static void connectSupplies(CreateSceneBuilder scene, SceneBuildingUtil util) {
        var select = util.select();
        var nestDrive = select.fromTo(NEST.below(2), NEST.below()).add(nestInputShafts(util));
        var fanDrive = select.fromTo(FAN.north(2), FAN.north());
        scene.world().showSection(nestDrive, Direction.SOUTH);
        scene.world().showSection(fanDrive, Direction.NORTH);
        setNestSpeed(scene, util, 64);
        setFanSpeed(scene, util, 32);
        caption(scene, 70, Vec3.atCenterOf(NEST_INPUT), "Drive the nest from below. Try 64 RPM.").attachKeyFrame();
        scene.idle(75);
        scene.rotateCameraY(-TURN_TO_DOOR);
        scene.idle(CAMERA_TURN_TICKS);
        caption(scene, 70, Vec3.atCenterOf(FAN.north(2)), "Drive the fan from the back. Try 32 RPM.");
        scene.idle(75);

        var heaters = heaters(util);
        scene.world().showSection(heaters, Direction.SOUTH);
        scene.overlay().showOutline(PonderPalette.INPUT, "heat_sources", heaters, 150);
        Vec3 heater = Vec3.atCenterOf(new BlockPos(3, 2, 3));
        caption(scene, 75, heater, "Heat the floor from below with Blaze Burners, Magma Blocks, or Primal Magma.");
        scene.idle(85);
        caption(scene, 55, heater, "Lava, fire, and lit campfires also provide heat.");
        scene.idle(65);

        var pumpDrive = select.fromTo(PUMP.below(), PUMP_INPUT);
        scene.world().showSection(select.fromTo(TANK.below(2), ELBOW).substract(pumpDrive), Direction.WEST);
        scene.world().showSection(pumpDrive, Direction.EAST);
        scene.world().setKineticSpeed(pumpDrive, 32);
        scene.world().setKineticSpeed(select.position(PUMP), -32);
        scene.world().modifyBlockEntity(TANK, FluidTankBlockEntity.class,
                tank -> tank.getTankInventory().setFluid(new FluidStack(Fluids.WATER, 1000)));
        scene.world().modifyBlockEntity(FAN, HumidityFanBlockEntity.class, HumidityFanBlockEntity::showWaterInPonder);
        scene.overlay().showLine(PonderPalette.BLUE, Vec3.atCenterOf(TANK), Vec3.atCenterOf(ELBOW), 55);
        scene.overlay().showLine(PonderPalette.BLUE, Vec3.atCenterOf(ELBOW), Vec3.atCenterOf(FAN), 55);
        caption(scene, 75, Vec3.atCenterOf(ELBOW), "Pump water into the fan through its bottom port.");
        scene.idle(80);
    }

    private static void incubateEgg(CreateSceneBuilder scene, SceneBuildingUtil util, Selection doors, Selection roof,
            BlockState egg) {
        scene.rotateCameraY(TURN_TO_DOOR);
        scene.idle(CAMERA_TURN_TICKS);
        setDoorOpen(scene, doors, true);
        scene.world().hideSection(roof, Direction.UP);
        scene.idle(SECTION_REVEAL_TICKS);
        caption(scene, 55, Vec3.atBottomCenterOf(EGG), "Open the door and place a dinosaur egg on the Rotating Nest.")
                .attachKeyFrame();
        scene.idle(15);
        scene.world().setBlock(EGG, egg, false);
        scene.world().showSection(util.select().position(EGG), Direction.DOWN);
        scene.idle(45);

        setDoorOpen(scene, doors, false);
        scene.world().showSection(roof, Direction.DOWN);
        caption(scene, 65, Vec3.atCenterOf(DOOR), "Close the door to incubate. An open door pauses the batch.");
        scene.idle(70);
        // Reveal the interior from the southwest without changing the chamber's block states.
        scene.world().hideSection(roof, Direction.UP);
        scene.world().hideSection(southWall(util), Direction.SOUTH);
        scene.world().hideSection(westWall(util), Direction.WEST);
        scene.idle(SECTION_REVEAL_TICKS);
        mist(scene, 60);

        Vec3 casing = util.vector().blockSurface(NEST.south(), Direction.SOUTH);
        caption(scene, 65, casing, "Engineer’s Goggles show temperature, humidity, and progress.");
        scene.idle(70);
        caption(scene, 55, casing, "Aim for optimal heat and humidity near 70 percent.")
                .colored(PonderPalette.GREEN);
        scene.idle(60);
    }

    private static void hatchAndImprint(CreateSceneBuilder scene, SceneBuildingUtil util, Selection doors) {
        var eggTop = Vec3.atCenterOf(EGG);
        caption(scene, 60, eggTop, "As incubation progresses, the shell cracks.").attachKeyFrame();
        for (int stage = 1; stage <= 2; stage++) {
            int hatch = stage;
            scene.world().modifyBlock(EGG, state -> state.setValue(HATCH, hatch), false);
            scene.idle(30);
        }
        setNestSpeed(scene, util, 0);
        scene.world().destroyBlock(EGG);
        var hatchling = scene.world().createEntity(level -> {
            Entity entity = BuiltInRegistries.ENTITY_TYPE.get(alex("subterranodon")).create(level);
            if (entity instanceof TamableAnimal baby) {
                baby.setAge(-24000);
                baby.setNoAi(true);
                baby.setNoGravity(true);
                baby.moveTo(EGG.getX() + 0.5, EGG.getY(), EGG.getZ() + 0.5, 0, 0);
            }
            return entity;
        });
        scene.idle(15);
        setDoorOpen(scene, doors, true);
        caption(scene, 55, eggTop, "Give the Imprintable hatchling a Trilocaris Tail.");
        scene.idle(65);
        showItemCue(scene, "alexscaves:trilocaris_tail");
        scene.effects().emitParticles(eggTop, scene.effects().particleEmitterWithinBlockSpace(ParticleTypes.HEART, Vec3.ZERO), 2, 12);
        scene.idle(45);
        scene.world().modifyEntity(hatchling, Entity::discard);
    }

    private static void cookEgg(CreateSceneBuilder scene, SceneBuildingUtil util, Selection doors, BlockState egg) {
        setDoorOpen(scene, doors, false);
        scene.world().setBlock(EGG, egg, false);
        setNestSpeed(scene, util, 64);
        setFanSpeed(scene, util, 64);
        mist(scene, 30);
        caption(scene, 75, Vec3.atCenterOf(FAN), "Running the fan too fast can make the chamber too humid.")
                .attachKeyFrame();
        scene.idle(80);
        setFanSpeed(scene, util, 32);

        var burner = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "blaze_burner"));
        var heaters = heaters(util);
        scene.world().setBlocks(heaters, burner.defaultBlockState()
                .setValue(BlazeBurnerBlock.HEAT_LEVEL, HeatLevel.SEETHING), false);
        scene.overlay().showOutline(PonderPalette.RED, "excess_heat", heaters, 50);
        caption(scene, 55, Vec3.atCenterOf(new BlockPos(5, 2, 5)), "Excessive heat stops incubation.")
                .colored(PonderPalette.RED);
        scene.idle(60);
        var target = Vec3.atCenterOf(EGG);
        caption(scene, 65, target, "An egg cooks if the chamber stays too hot.").colored(PonderPalette.RED);
        scene.effects().emitParticles(util.vector().topOf(EGG),
                scene.effects().simpleParticleEmitter(ParticleTypes.SMOKE, new Vec3(0, 0.025, 0)), 2, 40);
        scene.idle(55);
        BlockState cooked = BuiltInRegistries.BLOCK.get(IncubatorContent.id("cooked_subterranodon_egg")).defaultBlockState();
        scene.world().setBlock(EGG, cooked, true);
        setNestSpeed(scene, util, 0);
        scene.idle(15);
        setDoorOpen(scene, doors, true);
        caption(scene, 60, target, "Remove the cooked egg before starting another batch.");
        scene.idle(65);
    }

    private static Selection southWall(SceneBuildingUtil util) {
        return util.select().fromTo(DOOR.west(), DOOR.east().above());
    }

    private static Selection westWall(SceneBuildingUtil util) {
        return util.select().fromTo(2, 4, 3, 2, 5, 5);
    }

    private static void setDoorOpen(CreateSceneBuilder scene, Selection doors, boolean open) {
        scene.world().modifyBlocks(doors, state -> state.setValue(OPEN, open), false);
    }

    private static void showItemCue(CreateSceneBuilder scene, String item) {
        // Both cues appear during the door-side view, in the open space to the right of the chamber.
        Vec3 cue = Vec3.atCenterOf(DOOR).add(3.0, 0.4, 1.0);
        scene.overlay().showControls(cue, Pointing.LEFT, ITEM_CUE_TICKS).withItem(stack(item)).rightClick();
        scene.idle(ITEM_CUE_TICKS + 12);
    }

    private static void setNestSpeed(CreateSceneBuilder scene, SceneBuildingUtil util, float rpm) {
        scene.world().setKineticSpeed(util.select().fromTo(NEST.below(2), NEST), rpm);
        scene.world().setKineticSpeed(nestInputShafts(util), rpm);
        scene.world().modifyBlockEntity(NEST, RotatingNestBlockEntity.class, nest -> nest.setPonderSpeed(rpm));
    }

    private static Selection nestInputShafts(SceneBuildingUtil util) {
        return util.select().fromTo(NEST.below(2).south(), NEST_INPUT);
    }

    private static void setFanSpeed(CreateSceneBuilder scene, SceneBuildingUtil util, float rpm) {
        scene.world().setKineticSpeed(util.select().fromTo(FAN.north(2), FAN), rpm);
    }

    private static Selection heaters(SceneBuildingUtil util) {
        return util.select().fromTo(3, 2, 3, 3, 2, 5).substract(util.select().position(3, 2, 4))
                .add(util.select().fromTo(5, 2, 3, 5, 2, 5).substract(util.select().position(5, 2, 4)));
    }

    private static void mist(CreateSceneBuilder scene, int duration) {
        scene.effects().emitParticles(Vec3.atCenterOf(FAN).add(0, 0, 0.65),
                scene.effects().simpleParticleEmitter(ParticleTypes.CLOUD, new Vec3(0, 0.01, 0.035)), 2, duration);
    }

    private static TextElementBuilder caption(CreateSceneBuilder scene, int duration, Vec3 target, String text) {
        return scene.overlay().showText(duration).text(text).pointAt(target).placeNearTarget();
    }

    private static ItemStack stack(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
    }

    private static ResourceLocation alex(String path) {
        return ResourceLocation.fromNamespaceAndPath("alexscaves", path);
    }
}
