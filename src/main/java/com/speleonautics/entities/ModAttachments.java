package com.speleonautics.entities;

import com.speleonautics.Speleonautics;
import com.speleonautics.compat.harness.HarnessTorsoPose;
import com.speleonautics.compat.subterranodon.PackageDeliveryAnimation;
import com.speleonautics.compat.subterranodon.SubterranodonCargo;
import com.speleonautics.compat.subterranodon.ThrusterFlight;
import com.speleonautics.incubator.DinosaurImprinting;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Speleonautics.MOD_ID);
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<HarnessEquipment>> HARNESS_EQUIPMENT =
            ATTACHMENTS.register("harness_equipment", () -> AttachmentType.builder(() -> HarnessEquipment.EMPTY)
                    .serialize(HarnessEquipment.CODEC)
                    .sync(HarnessEquipment.STREAM_CODEC)
                    .build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<HarnessTorsoPose.Sample>> HARNESS_TORSO_POSE =
            ATTACHMENTS.register("harness_torso_pose", () -> AttachmentType.builder(() -> HarnessTorsoPose.Sample.DEFAULT)
                    .serialize(HarnessTorsoPose.Sample.CODEC).sync(HarnessTorsoPose.Sample.STREAM_CODEC).build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<SubterranodonCargo>> SUBTERRANODON_CARGO =
            ATTACHMENTS.register("subterranodon_cargo", () -> AttachmentType.builder(SubterranodonCargo::new)
                    .serialize(SubterranodonCargo.CODEC)
                    .sync(SubterranodonCargo.APPEARANCE)
                    .build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<PackageDeliveryAnimation>> PACKAGE_DELIVERY =
            ATTACHMENTS.register("package_delivery", () -> AttachmentType.builder(() -> PackageDeliveryAnimation.NONE)
                    .sync(PackageDeliveryAnimation.STREAM_CODEC)
                    .build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<ItemStack>> THRUSTER_HARNESS =
            ATTACHMENTS.register("thruster_harness", () -> AttachmentType.builder(() -> ItemStack.EMPTY)
                    .serialize(ItemStack.OPTIONAL_CODEC).sync(ItemStack.OPTIONAL_STREAM_CODEC).build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<ThrusterFlight.Controls>> THRUSTER_CONTROLS =
            ATTACHMENTS.register("thruster_controls", () -> AttachmentType.builder(() -> ThrusterFlight.Controls.IDLE).build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Double>> THRUSTER_BURN_REMAINDER =
            ATTACHMENTS.register("thruster_burn_remainder", () -> AttachmentType.builder(() -> 0.0).build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<ThrusterFlight.Output>> THRUSTER_OUTPUT =
            ATTACHMENTS.register("thruster_output", () -> AttachmentType.builder(() -> ThrusterFlight.Output.OFF)
                    .sync(ThrusterFlight.Output.STREAM_CODEC).build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<DinosaurImprinting.Bond>> DINOSAUR_IMPRINTING =
            ATTACHMENTS.register("dinosaur_imprinting", () -> AttachmentType.builder(() -> DinosaurImprinting.Bond.EMPTY)
                    .serialize(DinosaurImprinting.Bond.CODEC).build());

    private ModAttachments() {
    }
}
