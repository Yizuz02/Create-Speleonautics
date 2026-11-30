package com.speleonautics.entities;

import com.speleonautics.Speleonautics;
import com.speleonautics.compat.subterranodon.PackageDeliveryAnimation;
import com.speleonautics.compat.subterranodon.SubterranodonCargo;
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

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<SubterranodonCargo>> SUBTERRANODON_CARGO =
            ATTACHMENTS.register("subterranodon_cargo", () -> AttachmentType.builder(SubterranodonCargo::new)
                    .serialize(SubterranodonCargo.CODEC)
                    .sync(SubterranodonCargo.APPEARANCE)
                    .build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<PackageDeliveryAnimation>> PACKAGE_DELIVERY =
            ATTACHMENTS.register("package_delivery", () -> AttachmentType.builder(() -> PackageDeliveryAnimation.NONE)
                    .sync(PackageDeliveryAnimation.STREAM_CODEC)
                    .build());

    private ModAttachments() {
    }
}
