package com.speleonautics.ponder;

import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import com.speleonautics.Speleonautics;
import com.speleonautics.entities.HarnessEquipmentAccess;
import com.speleonautics.items.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.EntityElement;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

final class TremorsaurusMiningPonder {
    static final String SCENE = "tremorsaurus_harness_mining";

    private static final List<BlockPos> BEARINGS = List.of(
            new BlockPos(5, 4, 8), new BlockPos(9, 4, 8), new BlockPos(5, 7, 8), new BlockPos(9, 7, 8));
    private static final Vec3 START = new Vec3(7.5, 1, 5.5);
    private static final BlockPos DECK_CENTER = new BlockPos(7, 5, 5);
    private static final Vec3 DECK_ALIGNMENT = DinosaurPonder.tremorsaurusDeckOffset(START, 0, DECK_CENTER);
    private static final int SPIN_UP = 20;
    private static final int APPROACH = 26;
    private static final int ADVANCE = 16;
    private static final int BREAK_STEPS = 9;
    private static final int BREAK_INTERVAL = 3;
    private static final int RUN_TIME = SPIN_UP + APPROACH + 2 * ADVANCE + 2 * BREAK_STEPS * BREAK_INTERVAL;

    private TremorsaurusMiningPonder() {}

    static void mining(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = DinosaurPonder.begin(builder, SCENE, "Mining with a Tremorsaurus", 15, 0.58F, -0.7F);
        var select = util.select();
        var world = scene.world();
        var dinosaur = DinosaurPonder.dinosaur(scene, "tremorsaurus", START, 0);
        var harness = ModItems.TREMORSAURUS_HARNESS.get().getDefaultInstance();
        var limestone = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("alexscaves", "limestone"));
        var limestoneItem = limestone.asItem().getDefaultInstance();
        world.modifyEntity(dinosaur, entity -> HarnessEquipmentAccess.set(entity, harness));

        var panels = select.fromTo(DECK_CENTER.offset(-1, 0, -1), DECK_CENTER.offset(1, 0, 1))
                .substract(select.position(DECK_CENTER.south()));
        var machine = select.fromTo(4, 4, 3, 10, 7, 8).substract(panels);
        var platform = world.showIndependentSection(panels, Direction.DOWN);
        world.moveSection(platform, DECK_ALIGNMENT, 0);
        DinosaurPonder.caption(scene, 65, "This mining rig rides on the Tremorsaurus’s harness.").attachKeyFrame();
        scene.idle(20);
        world.showSectionAndMerge(machine, Direction.DOWN, platform);

        var sections = new ArrayList<ElementLink<WorldSectionElement>>();
        sections.add(platform);
        for (BlockPos bearing : BEARINGS) {
            BlockPos hub = bearing.south();
            Selection cutters = select.position(hub);
            for (BlockPos wheel : wheelPositions(hub)) {
                cutters = cutters.add(select.position(wheel));
            }
            var head = world.showIndependentSection(cutters, Direction.NORTH);
            world.configureCenterOfRotation(head, Vec3.atCenterOf(hub));
            world.moveSection(head, DECK_ALIGNMENT, 0);
            sections.add(head);
        }
        scene.rotateCameraY(-65);
        scene.idle(50);

        var engines = select.fromTo(5, 6, 3, 9, 6, 3);
        world.modifyBlockEntityNBT(engines, BlockEntity.class, tag -> {
            tag.putBoolean("SuperHeated", true);
            tag.putInt("BurnTime", 1600);
        });
        DinosaurPonder.caption(scene, 74,
                "Five portable engines drive four Borehead Bearings through the Create gear train.").attachKeyFrame();
        scene.idle(15);
        var input = select.fromTo(5, 6, 3, 9, 6, 4).add(select.position(7, 6, 5));
        var reverse = select.fromTo(4, 4, 8, 4, 7, 8).add(select.fromTo(4, 6, 6, 4, 6, 7));
        world.setKineticSpeed(input, 64);
        world.setKineticSpeed(reverse, -128);
        world.setKineticSpeed(machine.copy().substract(input).substract(reverse), 128);
        scene.effects().rotationSpeedIndicator(new BlockPos(7, 7, 5));
        scene.idle(62);

        world.showSection(select.fromTo(4, 3, 12, 10, 8, 13), Direction.SOUTH);
        DinosaurPonder.caption(scene, 105,
                "The rotating Rock Cutting Wheels bore through Cavern Limestone as the Tremorsaurus advances.")
                .attachKeyFrame();
        float rotation = -9.6f * RUN_TIME;
        for (int i = 0; i < BEARINGS.size(); i++) {
            world.rotateBearing(BEARINGS.get(i), rotation, RUN_TIME);
            world.rotateSection(sections.get(i + 1), 0, 0, rotation, RUN_TIME);
        }
        spinCutters(scene, util);
        scene.idle(SPIN_UP);
        advance(scene, dinosaur, sections, 0, 2, APPROACH);
        cutLayer(scene, limestoneItem, 12, 9);
        advance(scene, dinosaur, sections, 2, 3, ADVANCE);
        cutLayer(scene, limestoneItem, 13, 18);
        advance(scene, dinosaur, sections, 3, 5, ADVANCE);
        world.setKineticSpeed(machine, 0);

        var exampleBarrel = BEARINGS.getLast().south(6);
        DinosaurPonder.caption(scene, 65, "Each borehead gathers what it mines in its rotating barrel.").attachKeyFrame();
        scene.overlay().showControls(util.vector().topOf(exampleBarrel).add(DECK_ALIGNMENT), Pointing.DOWN, 45)
                .withItem(limestoneItem);
        scene.idle(70);
        scene.markAsFinished();
    }

    private static List<BlockPos> wheelPositions(BlockPos hub) {
        return List.of(hub.west(), hub.east(), hub.above(), hub.below());
    }

    private static void spinCutters(CreateSceneBuilder scene, SceneBuildingUtil util) {
        // Offroad is optional. Reuse its own wheel animation when the Ponder API is present.
        try {
            var offroad = Class.forName("dev.ryanhcode.offroad.content.ponder.scenes.BoreheadBearingScenes");
            var spin = offroad.getMethod("spinRockCutters", CreateSceneBuilder.class, Selection.class,
                    Selection.class, int.class, int.class);
            var select = util.select();
            for (BlockPos bearing : BEARINGS) {
                BlockPos hub = bearing.south();
                var sides = select.position(hub.west()).add(select.position(hub.east()));
                var vertical = select.position(hub.below()).add(select.position(hub.above()));
                spin.invoke(null, scene, sides, vertical, 10, RUN_TIME);
            }
        } catch (ReflectiveOperationException | LinkageError exception) {
            Speleonautics.LOGGER.debug("Could not animate individual Rock Cutting Wheels in the harness Ponder", exception);
        }
    }

    private static void advance(CreateSceneBuilder scene, ElementLink<EntityElement> dinosaur,
            List<ElementLink<WorldSectionElement>> sections, int from, int to, int ticks) {
        DinosaurPonder.move(scene, dinosaur, START.add(0, 0, from), START.add(0, 0, to), ticks,
                sections, DECK_ALIGNMENT.add(0, 0, from));
        scene.idle(ticks);
    }

    private static void cutLayer(CreateSceneBuilder scene, ItemStack limestone, int z, int totalPerBarrel) {
        var world = scene.world();
        var targets = new ArrayList<BlockPos>();
        for (BlockPos bearing : BEARINGS) {
            var center = new BlockPos(bearing.getX(), bearing.getY(), z);
            for (BlockPos target : BlockPos.betweenClosed(center.offset(-1, -1, 0), center.offset(1, 1, 0))) {
                targets.add(target.immutable());
            }
        }
        for (int step = 0; step < BREAK_STEPS; step++) {
            targets.forEach(world::incrementBlockBreakingProgress);
            scene.idle(BREAK_INTERVAL);
        }
        targets.forEach(world::destroyBlock);
        for (BlockPos bearing : BEARINGS) {
            world.modifyBlockEntity(bearing.south(), BarrelBlockEntity.class,
                    barrel -> barrel.setItem(0, limestone.copyWithCount(totalPerBarrel)));
        }
    }
}
