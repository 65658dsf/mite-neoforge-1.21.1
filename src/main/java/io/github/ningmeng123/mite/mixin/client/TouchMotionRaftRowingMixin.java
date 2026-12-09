package io.github.ningmeng123.mite.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.ningmeng123.mite.entity.FourPersonRaft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.Boat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Let Touch 'n Motion release its bow-seat and two-paddle IK targets on the wide raft. @author NingMeng123 */
@Pseudo
@Mixin(targets = {"strm.touchnmotion.ride.BoatRide", "strm.touchnmotion.ride.BoatPassenger"}, remap = false)
public abstract class TouchMotionRaftRowingMixin {
    @ModifyExpressionValue(method = "collect", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/AbstractClientPlayer;getVehicle()Lnet/minecraft/world/entity/Entity;"), require = 0)
    private Entity mite$useSeatPaddle(Entity vehicle) {
        return vehicle instanceof Boat boat && boat.getVariant() == FourPersonRaft.TYPE.getValue() ? null : vehicle;
    }
}
