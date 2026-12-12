package com.speleonautics.ponder;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltPart;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import com.simibubi.create.foundation.ponder.element.BeltItemElement;
import com.speleonautics.belt.ReinforcedBeltConfig;
import com.speleonautics.belt.ReinforcedBelts;
import com.speleonautics.items.ModItems;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.instruction.TickingInstruction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

final class ReinforcedBeltPonder {
    static final String SCENE = "reinforced_belt";
    private static final int BASE_SIZE = 5;
    private static final int LENGTH = 50;
    private static final int PAN_TICKS = 74;
    private static final int TRAVEL_RPM = 192;
    private static final int TRAVEL_TICKS = (int) Math.ceil(LENGTH * 480.0 / Math.abs(TRAVEL_RPM)) + 8;
    private static final BlockPos FIRST = new BlockPos(2, 1, 2);
    private static final BlockPos LAST = FIRST.east(LENGTH - 1);
    private static final BlockPos DRIVE_COG = LAST.south(3);
    private static final BlockPos LARGE_DRIVE_COG = DRIVE_COG.west().below();
    private static final BlockPos DEPOT = FIRST.west();
    private static final Vec3 FAR_VIEW = new Vec3(LENGTH - 1, 0, 0);
    // Top faces of Create's horizontal shaft and belt models, in model pixels.
    private static final int SHAFT_TOP = 10;
    private static final int BELT_TOP = 13;

    private ReinforcedBeltPonder() {}

    static void introduction(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CreateSceneBuilder(builder);
        var select = util.select();
        var world = scene.world();
        var connector = ModItems.REINFORCED_BELT_CONNECTOR.get().getDefaultInstance();

        scene.title(SCENE, "Using Reinforced Mechanical Belts");
        scene.configureBasePlate(0, 0, BASE_SIZE);
        scene.scaleSceneView(0.76F);
        scene.setSceneOffsetY(-0.5F);
        scene.removeShadow();
        scene.showBasePlate();
        world.showSection(select.fromTo(BASE_SIZE, 0, 0, LAST.getX() + 2, 0, BASE_SIZE - 1), Direction.UP);
        var drive = select.fromTo(LAST, DRIVE_COG);
        world.showSection(select.position(FIRST).add(drive), Direction.DOWN);
        world.showSection(select.position(LARGE_DRIVE_COG), Direction.UP);
        world.setKineticSpeed(drive, TRAVEL_RPM);
        world.setKineticSpeed(select.position(LARGE_DRIVE_COG), -TRAVEL_RPM / 2.0F);
        scene.idle(18);

        Vec3 firstShaftTop = topSurface(FIRST, SHAFT_TOP);
        scene.overlay().showText(72).attachKeyFrame().placeNearTarget().pointAt(firstShaftTop)
                .text("Reinforced belts work just like Mechanical Belts, and can reach much farther.");
        scene.idle(77);
        scene.overlay().showText(62).placeNearTarget().pointAt(firstShaftTop)
                .text("Right-click the first shaft with a Reinforced Belt Connector.");
        scene.overlay().showControls(firstShaftTop, Pointing.DOWN, 32).rightClick().withItem(connector);
        scene.idle(12);
        scene.overlay().showOutline(PonderPalette.GREEN, FIRST, select.position(FIRST), 44);
        scene.idle(53);

        panToSecondShaft(scene);
        scene.idle(PAN_TICKS + 5);
        Vec3 lastShaftTop = topSurface(LAST, SHAFT_TOP);
        scene.overlay().showText(62).attachKeyFrame().placeNearTarget().pointAt(lastShaftTop)
                .text("Right-click the second aligned shaft to connect the belt.");
        scene.overlay().showControls(lastShaftTop, Pointing.DOWN, 30).rightClick().withItem(connector);
        scene.idle(27);
        buildBelt(scene, util);
        world.showSection(select.fromTo(FIRST.east(), LAST.west()), Direction.DOWN);
        world.showSection(select.position(DEPOT), Direction.DOWN);
        scene.idle(40);

        scene.overlay().showText(78).attachKeyFrame().placeNearTarget().pointAt(topSurface(LAST, BELT_TOP))
                .text("This " + LENGTH + "-block belt carries Pewen Rubber back to the first shaft.");
        scene.overlay().showOutline(PonderPalette.GREEN, LAST, select.position(LAST), 74);
        scene.effects().rotationDirectionIndicator(LAST);
        scene.idle(81);
        var rubber = world.createItemOnBelt(LAST, Direction.UP, ModItems.PEWEN_RUBBER.get().getDefaultInstance());
        followRubber(scene, rubber);
        scene.idle(TRAVEL_TICKS);
        scene.effects().indicateSuccess(DEPOT);
        scene.overlay().showText(98).attachKeyFrame().placeNearTarget().pointAt(topSurface(FIRST, BELT_TOP))
                .text("A reinforced belt can span up to " + ReinforcedBeltConfig.DEFAULT_LENGTH + " blocks, including both shafts.");
        scene.idle(102);
        scene.markAsFinished();
    }

    private static Vec3 topSurface(BlockPos pos, int heightInPixels) {
        return Vec3.atLowerCornerWithOffset(pos, 0.5, heightInPixels / 16.0, 0.5);
    }

    private static void buildBelt(CreateSceneBuilder scene, SceneBuildingUtil util) {
        var select = util.select();
        var world = scene.world();
        var belt = AllBlocks.BELT.getDefaultState().setValue(ReinforcedBelts.REINFORCED, true)
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST);
        world.setBlocks(select.position(FIRST), belt.setValue(BeltBlock.PART, BeltPart.START), false);
        world.setBlocks(select.fromTo(FIRST.east(), LAST.west()), belt.setValue(BeltBlock.PART, BeltPart.MIDDLE), false);
        world.setBlocks(select.position(LAST), belt.setValue(BeltBlock.PART, BeltPart.END), false);
        for (int i = 0; i < LENGTH; i++) {
            int index = i;
            world.modifyBlockEntity(FIRST.east(i), BeltBlockEntity.class, segment -> {
                segment.setController(FIRST);
                segment.beltLength = LENGTH;
                segment.index = index;
            });
        }
        world.setKineticSpeed(select.fromTo(FIRST, LAST), TRAVEL_RPM);
    }

    private static void panToSecondShaft(CreateSceneBuilder scene) {
        scene.addInstruction(new TickingInstruction(false, PAN_TICKS) {
            @Override
            public void tick(PonderScene ponder) {
                super.tick(ponder);
                double progress = (double) (totalTicks - remainingTicks) / totalTicks;
                double eased = Mth.smoothstep(progress);
                PonderCameraPan.set(ponder, FAR_VIEW.scale(eased));
            }
        });
    }

    private static void followRubber(CreateSceneBuilder scene, ElementLink<BeltItemElement> rubber) {
        scene.addInstruction(new TickingInstruction(false, TRAVEL_TICKS) {
            @Override
            public void tick(PonderScene ponder) {
                super.tick(ponder);
                ponder.resolveOptional(rubber).ifPresent(item -> item.ifPresent(stack -> {
                    double distance = Mth.clamp(stack.beltPosition - 0.5, 0, LENGTH - 1);
                    PonderCameraPan.set(ponder, new Vec3(distance, 0, 0));
                }));
            }
        });
    }
}
