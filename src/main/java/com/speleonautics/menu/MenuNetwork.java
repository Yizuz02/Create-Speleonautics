package com.speleonautics.menu;

import com.speleonautics.Speleonautics;
import com.speleonautics.compat.harness.HarnessEquipHandler;
import com.speleonautics.compat.subterranodon.SubterranodonDropPayload;
import com.speleonautics.compat.subterranodon.ThrusterInputPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.extensions.IPlayerExtension;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

@EventBusSubscriber(modid = Speleonautics.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class MenuNetwork {
    private MenuNetwork() {
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(ThrusterInputPayload.TYPE, ThrusterInputPayload.STREAM_CODEC, ThrusterInputPayload::handle);
        registrar.playToServer(SubterranodonDropPayload.TYPE, SubterranodonDropPayload.STREAM_CODEC,
                SubterranodonDropPayload::handle);
        registrar.playToServer(OpenTremorsaurusMenuPayload.TYPE, OpenTremorsaurusMenuPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (!(context.player() instanceof ServerPlayer player)) {
                        return;
                    }
                    var vehicle = player.getVehicle();
                    if (vehicle instanceof net.minecraft.world.entity.LivingEntity dinosaur
                            && HarnessEquipHandler.isHarnessable(dinosaur)) {
                        ((IPlayerExtension) player).openMenu(
                                new TremorsaurusMenuProvider(dinosaur),
                                buffer -> buffer.writeVarInt(dinosaur.getId()));
                    }
                });
    }
}
