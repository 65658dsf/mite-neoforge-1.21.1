package io.github.ningmeng123.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.ningmeng123.mite.entity.FourPersonRaft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Two forward-facing rows on the raft deck. @author NingMeng123 */
@Mixin(Boat.class)
public abstract class FourPersonRaftMixin {
    @ModifyReturnValue(method = "getMaxPassengers", at = @At("RETURN"))
    private int mite$raftCapacity(int original) {
        return ((Boat)(Object)this).getVariant() == FourPersonRaft.TYPE.getValue() ? 4 : original;
    }

    @ModifyReturnValue(method = "getPassengerAttachmentPoint", at = @At("RETURN"))
    private Vec3 mite$raftSeat(Vec3 original, Entity passenger, EntityDimensions dimensions, float scale) {
        Boat boat = (Boat)(Object)this;
        if (boat.getVariant() != FourPersonRaft.TYPE.getValue()) return original;
        int seat = boat.getPassengers().indexOf(passenger);
        double side = seat % 2 == 0 ? 0.33 : -0.33;
        double forward = seat < 2 ? 0.44 : -0.44;
        return new Vec3(side, original.y, forward).yRot(-boat.getYRot() * (float)(Math.PI / 180.0));
    }
}
