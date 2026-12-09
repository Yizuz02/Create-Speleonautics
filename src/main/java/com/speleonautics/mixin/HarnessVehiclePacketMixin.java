package com.speleonautics.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.speleonautics.compat.harness.HarnessSubLevelManager;
import com.speleonautics.compat.subterranodon.ThrusterFlight;
import net.minecraft.network.protocol.game.ClientboundMoveVehiclePacket;
import net.minecraft.network.protocol.game.ServerboundMoveVehiclePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ServerGamePacketListenerImpl.class, remap = false)
public abstract class HarnessVehiclePacketMixin {
    @Shadow
    public ServerPlayer player;

    @Shadow
    private static double clampHorizontal(double value) {
        throw new AssertionError();
    }

    @Shadow
    private static double clampVertical(double value) {
        throw new AssertionError();
    }

    @ModifyExpressionValue(method = "handleMoveVehicle", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;isNoGravity()Z"))
    private boolean speleonautics$acceptFueledAscent(boolean noGravity) {
        // The server has already charged the harness for the lift.
        return noGravity || this.player.getRootVehicle() instanceof ThrusterFlight.PoweredAscent mount
                && mount.speleonautics$isPoweredAscent(this.player);
    }

    @Inject(method = "handleMoveVehicle", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"),
            cancellable = true)
    private void speleonautics$checkVehicleDeck(ServerboundMoveVehiclePacket packet, CallbackInfo callback) {
        Entity vehicle = this.player.getRootVehicle();
        Vec3 target = new Vec3(clampHorizontal(packet.getX()), clampVertical(packet.getY()), clampHorizontal(packet.getZ()));
        // Vanilla can snap a rider-controlled vehicle to the packet position after Entity.move clips it.
        if (HarnessSubLevelManager.blocksVehicleMove(vehicle, target, Mth.wrapDegrees(packet.getYRot()))) {
            ((ServerGamePacketListenerImpl) (Object) this).send(new ClientboundMoveVehiclePacket(vehicle));
            callback.cancel();
        }
    }

    @Inject(method = "handleMoveVehicle", at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD,
            target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;vehicleLastGoodZ:D"))
    private void speleonautics$syncVehicleDeck(ServerboundMoveVehiclePacket packet, CallbackInfo callback) {
        HarnessSubLevelManager.syncVehiclePose(this.player.getRootVehicle());
    }
}
