package com.speleonautics.ponder;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltPart;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import com.speleonautics.belt.ReinforcedBeltConfig;
import com.speleonautics.belt.ReinforcedBelts;
import com.speleonautics.items.ModItems;
import net.createmod.catnip.math.Pointing;
import net.createmod.catnip.nbt.NBTHelper;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

final class ReinforcedBeltPonder {
    static final String SCENE = "reinforced_belt";
    private static final int SIZE = 12;
    private static final float BELT_SPEED = -96;
    private static final BlockPos FIRST = new BlockPos(2, 2, 5);
    private static final BlockPos SECOND = FIRST.east(5);
    private static final BlockPos EXTENSION = SECOND.east();
    private static final BlockPos SPLIT = FIRST.east(2);
    private static final BlockPos MOTOR = FIRST.north();
    private static final BlockPos FUNNEL = SECOND.above();

    private ReinforcedBeltPonder() {}

    static void introduction(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CreateSceneBuilder(builder);
        var select = util.select();
        var world = scene.world();
        var reinforced = ModItems.REINFORCED_BELT_CONNECTOR.get().getDefaultInstance();
        scene.title(SCENE, "Using Reinforced Mechanical Belts");
        scene.configureBasePlate(0, 0, SIZE);
        scene.scaleSceneView(0.74F);
        scene.setSceneOffsetY(-0.6F);
        scene.showBasePlate();
        world.showSection(select.layer(1), Direction.DOWN);
        world.showSection(select.position(FIRST).add(select.position(SECOND)).add(select.position(MOTOR)), Direction.DOWN);
        world.setKineticSpeed(select.position(MOTOR).add(select.position(FIRST)), BELT_SPEED);
        scene.idle(20);

        scene.overlay().showText(76).attachKeyFrame().pointAt(util.vector().topOf(FIRST))
                .text("Right-click two aligned shafts with a Reinforced Belt Connector.");
        click(scene, util, FIRST, reinforced);
        scene.idle(35);
        click(scene, util.vector().topOf(SECOND), reinforced);
        scene.idle(20);
        setBelt(scene, util, FIRST, SECOND, true, BELT_SPEED);
        world.showSection(select.fromTo(FIRST.east(), SECOND.west()), Direction.DOWN);
        world.showSection(select.fromTo(FUNNEL, FUNNEL.east()), Direction.DOWN);
        scene.effects().rotationDirectionIndicator(SECOND);
        scene.idle(20);
        sendRubber(scene);

        scene.overlay().showOutline(PonderPalette.GREEN, "span", select.fromTo(FIRST, SECOND), 90);
        scene.overlay().showText(86).attachKeyFrame().pointAt(util.vector().topOf(SECOND))
                .text("The default limit is " + ReinforcedBeltConfig.DEFAULT_LENGTH
                        + " segments, including both endpoints. The server can change it.");
        scene.idle(92);
        scene.overlay().showText(72).pointAt(util.vector().topOf(FIRST))
                .text("Load every chunk along the route before placing or editing the belt.");
        scene.idle(78);

        scene.overlay().showText(66).attachKeyFrame().pointAt(util.vector().topOf(SECOND))
                .text("Use the reinforced connector on the outer half of an end to extend it.");
        click(scene, util.vector().topOf(SECOND).add(0.35, 0, 0), reinforced);
        scene.idle(24);
        setBelt(scene, util, FIRST, EXTENSION, true, BELT_SPEED);
        world.showSection(select.position(EXTENSION), Direction.WEST);
        scene.idle(44);
        scene.overlay().showText(72).pointAt(util.vector().topOf(SPLIT))
                .text("Use a Wrench to split the belt. In Survival, carry a reinforced connector and any missing shafts.");
        click(scene, util.vector().topOf(SPLIT).add(0.35, 0, 0), AllItems.WRENCH.asStack());
        scene.idle(27);
        setBelt(scene, util, FIRST, SPLIT, true, BELT_SPEED);
        setBelt(scene, util, SPLIT.east(), EXTENSION, true, 0);
        scene.idle(50);
        scene.overlay().showText(65).pointAt(util.vector().topOf(SPLIT))
                .text("Use the matching connector at the seam to join the reinforced belts again.");
        click(scene, util.vector().topOf(SPLIT).add(0.35, 0, 0), reinforced);
        scene.idle(25);
        setBelt(scene, util, FIRST, EXTENSION, true, BELT_SPEED);
        scene.idle(46);

        setBelt(scene, util, EXTENSION.east(), EXTENSION.east(2), false, 0);
        world.showSection(select.fromTo(EXTENSION.east(), EXTENSION.east(2)), Direction.EAST);
        scene.overlay().showText(77).pointAt(util.vector().topOf(EXTENSION))
                .text("Standard and reinforced belts must stay separate.");
        scene.overlay().showOutline(PonderPalette.RED, "seam", select.fromTo(EXTENSION, EXTENSION.east()), 75);
        click(scene, util.vector().topOf(EXTENSION).add(0.35, 0, 0), AllItems.BELT_CONNECTOR.asStack());
        scene.idle(85);

        scene.overlay().showText(74).attachKeyFrame().pointAt(util.vector().topOf(FIRST.east()))
                .text("Dye or case a reinforced belt just like a standard Mechanical Belt.");
        click(scene, util, FIRST.east(), Items.ORANGE_DYE.getDefaultInstance());
        scene.idle(25);
        world.modifyBlockEntityNBT(select.fromTo(FIRST, EXTENSION), BeltBlockEntity.class,
                data -> NBTHelper.writeEnum(data, "Dye", DyeColor.ORANGE));
        BlockPos casing = FIRST.east(2);
        click(scene, util, casing, AllBlocks.ANDESITE_CASING.asStack());
        scene.idle(25);
        world.modifyBlockEntity(casing, BeltBlockEntity.class, belt -> belt.setCasingType(BeltBlockEntity.CasingType.ANDESITE));
        sendRubber(scene);
        scene.markAsFinished();
    }

    private static void setBelt(CreateSceneBuilder scene, SceneBuildingUtil util, BlockPos start, BlockPos end,
            boolean reinforced, float speed) {
        var select = util.select();
        var world = scene.world();
        var state = AllBlocks.BELT.getDefaultState().setValue(ReinforcedBelts.REINFORCED, reinforced)
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST);
        int length = ReinforcedBelts.segmentCount(start, end);
        for (int i = 0; i < length; i++) {
            int index = i;
            BlockPos pos = start.east(i);
            BeltPart part = i == 0 ? BeltPart.START : i == length - 1 ? BeltPart.END : BeltPart.MIDDLE;
            world.setBlocks(select.position(pos), state.setValue(BeltBlock.PART, part), false);
            world.modifyBlockEntity(pos, BeltBlockEntity.class, belt -> {
                belt.setController(start);
                belt.beltLength = length;
                belt.index = index;
            });
        }
        world.setKineticSpeed(select.fromTo(start, end), speed);
    }

    private static void click(CreateSceneBuilder scene, SceneBuildingUtil util, BlockPos pos, ItemStack item) {
        click(scene, util.vector().topOf(pos), item);
    }

    private static void click(CreateSceneBuilder scene, Vec3 position, ItemStack item) {
        scene.overlay().showControls(position, Pointing.DOWN, 28).rightClick().withItem(item);
    }

    private static void sendRubber(CreateSceneBuilder scene) {
        scene.world().createItemOnBeltLike(FIRST, Direction.UP, ModItems.PEWEN_RUBBER.get().getDefaultInstance());
        scene.idle(24);
        scene.world().removeItemsFromBelt(SECOND);
        scene.world().flapFunnel(FUNNEL, false);
        scene.idle(17);
    }
}
