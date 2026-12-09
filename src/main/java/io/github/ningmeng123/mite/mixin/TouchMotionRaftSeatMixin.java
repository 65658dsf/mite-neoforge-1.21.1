package io.github.ningmeng123.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.ningmeng123.mite.entity.FourPersonRaft;
import net.minecraft.world.entity.vehicle.Boat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** The wide raft supplies its own two-by-two seating on both logical sides. @author NingMeng123 */
@Pseudo
@Mixin(targets = "strm.touchnmotion.ride.BoatSeats", remap = false)
public abstract class TouchMotionRaftSeatMixin {
    @ModifyReturnValue(method = {"inBow", "riderAft"}, at = @At("RETURN"), require = 0)
    private static boolean mite$keepRaftSeat(boolean moved, Boat boat) {
        return moved && boat.getVariant() != FourPersonRaft.TYPE.getValue();
    }
}
