package com.speleonautics.ponder;

import com.simibubi.create.foundation.item.ItemDescription;
import com.simibubi.create.foundation.item.KineticStats;
import com.simibubi.create.foundation.item.TooltipModifier;
import com.simibubi.create.infrastructure.ponder.AllCreatePonderTags;
import com.speleonautics.Speleonautics;
import com.speleonautics.belt.client.ReinforcedBeltSprites;
import com.speleonautics.blocks.ModBlocks;
import com.speleonautics.incubator.IncubatorContent;
import com.speleonautics.incubator.client.IncubatorPonder;
import com.speleonautics.items.ModItems;
import net.createmod.catnip.lang.FontHelper;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.registration.PonderTagRegistrationHelper;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

@EventBusSubscriber(modid = Speleonautics.MOD_ID, value = Dist.CLIENT)
public final class SpeleonauticsPonder implements PonderPlugin {
    private static final ResourceLocation INCUBATION = IncubatorContent.id("mechanical_incubation");
    private static final ResourceLocation HARNESSES = IncubatorContent.id("dinosaur_harnesses");
    private static final ResourceLocation DELIVERIES = IncubatorContent.id("subterranodon_deliveries");

    @SubscribeEvent
    public static void register(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            PonderIndex.addPlugin(new SpeleonauticsPonder());
            ReinforcedBeltSprites.register();
            var connector = ModItems.REINFORCED_BELT_CONNECTOR.get();
            TooltipModifier.REGISTRY.register(connector, new ItemDescription.Modifier(connector, FontHelper.Palette.STANDARD_CREATE));
            var nest = IncubatorContent.NEST.get();
            var fan = IncubatorContent.FAN.get();
            TooltipModifier.REGISTRY.register(nest.asItem(), new KineticStats(nest));
            TooltipModifier.REGISTRY.register(fan.asItem(), new KineticStats(fan));
        });
    }

    @Override
    public String getModId() {
        return Speleonautics.MOD_ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(ModItems.REINFORCED_BELT_CONNECTOR.getId())
                .addStoryBoard(ReinforcedBeltPonder.SCENE, ReinforcedBeltPonder::introduction,
                        AllCreatePonderTags.KINETIC_RELAYS, AllCreatePonderTags.LOGISTICS);
        helper.forComponents(IncubatorContent.NEST.getId(), IncubatorContent.FAN.getId(),
                IncubatorContent.CASING.getId(), IncubatorContent.PANEL.getId())
                .addStoryBoard(IncubatorPonder.SCENE_ID, IncubatorPonder::incubation);
        var tremorsaurus = helper.forComponents(ModItems.TREMORSAURUS_HARNESS.getId(), ModItems.HARNESS_PANEL.getId())
                .addStoryBoard(DinosaurPonder.TREMORSAURUS, DinosaurPonder::tremorsaurusHarness);
        if (ModList.get().isLoaded("offroad")) {
            tremorsaurus.addStoryBoard(TremorsaurusMiningPonder.SCENE, TremorsaurusMiningPonder::mining,
                    entry -> entry.orderAfter(DinosaurPonder.TREMORSAURUS));
        }
        helper.addStoryBoard(ModItems.THRUSTER_HARNESS.getId(), DinosaurPonder.THRUSTERS, DinosaurPonder::thrusterHarness);
        var filter = ModItems.PRIMORDIAL_FILTER.getId();
        helper.addStoryBoard(filter, PrimordialFilterPonder.EQUIPMENT, PrimordialFilterPonder::equipment);
        helper.addStoryBoard(filter, PrimordialFilterPonder.ADDRESS, PrimordialFilterPonder::address)
                .orderAfter(PrimordialFilterPonder.EQUIPMENT);
        helper.addStoryBoard(filter, PrimordialFilterPonder.PLAYER, PrimordialFilterPonder::player)
                .orderAfter(PrimordialFilterPonder.ADDRESS);
        helper.addStoryBoard(filter, PrimordialFilterPonder.ENTITY, PrimordialFilterPonder::entity)
                .orderAfter(PrimordialFilterPonder.PLAYER);
        helper.addStoryBoard(filter, PrimordialFilterPonder.COORDINATE, PrimordialFilterPonder::coordinate)
                .orderAfter(PrimordialFilterPonder.ENTITY);
    }

    @Override
    public void registerTags(PonderTagRegistrationHelper<ResourceLocation> helper) {
        helper.addToTag(AllCreatePonderTags.KINETIC_RELAYS).add(ModItems.REINFORCED_BELT_CONNECTOR.getId());
        helper.addToTag(AllCreatePonderTags.LOGISTICS).add(ModItems.REINFORCED_BELT_CONNECTOR.getId());
        helper.registerTag(INCUBATION).addToIndex().item(IncubatorContent.NEST.get())
                .title("Mechanical Incubation")
                .description("Build a chamber and hatch dinosaur eggs with rotation, heat and water.").register();
        helper.addToTag(INCUBATION).add(IncubatorContent.NEST.getId()).add(IncubatorContent.FAN.getId())
                .add(IncubatorContent.CASING.getId()).add(IncubatorContent.PANEL.getId());

        helper.registerTag(HARNESSES).addToIndex().item(ModItems.TREMORSAURUS_HARNESS.get())
                .title("Dinosaur Harnesses")
                .description("Carry builds on a Tremorsaurus or power a Subterranodon's flight.").register();
        helper.addToTag(HARNESSES).add(ModItems.TREMORSAURUS_HARNESS.getId()).add(ModBlocks.HARNESS_PANEL.getId())
                .add(ModItems.THRUSTER_HARNESS.getId());

        helper.registerTag(DELIVERIES).addToIndex().item(ModItems.PRIMORDIAL_FILTER.get())
                .title("Subterranodon Deliveries")
                .description("Send packages and drop payloads using a tamed Subterranodon.").register();
        helper.addToTag(DELIVERIES).add(ModItems.PRIMORDIAL_FILTER.getId());

        helper.addToTag(AllCreatePonderTags.KINETIC_APPLIANCES).add(IncubatorContent.NEST.getId())
                .add(IncubatorContent.FAN.getId());
        helper.addToTag(AllCreatePonderTags.DISPLAY_SOURCES).add(IncubatorContent.NEST.getId())
                .add(IncubatorContent.PANEL.getId());
    }
}
