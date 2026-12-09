package io.github.ningmeng123.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.ningmeng123.mite.entity.FourPersonRaft;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Two forward-facing rows on the raft deck. @author NingMeng123 */
@Mixin(Boat.class)
public abstract class FourPersonRaftMixin extends VehicleEntity {
    @Shadow @Final private static EntityDataAccessor<Integer> DATA_ID_TYPE;
    @Shadow public abstract Boat.Type getVariant();

    protected FourPersonRaftMixin(EntityType<?> type, Level level) { super(type, level); }

    @Override public EntityDimensions getDimensions(Pose pose) {
        EntityDimensions base = super.getDimensions(pose);
        return getVariant() == FourPersonRaft.TYPE.getValue() ? base.scale(FourPersonRaft.WIDTH / base.width(), 1F) : base;
    }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_ID_TYPE.equals(key)) refreshDimensions();
    }

    @ModifyReturnValue(method = "getMaxPassengers", at = @At("RETURN"))
    private int mite$raftCapacity(int original) {
        return getVariant() == FourPersonRaft.TYPE.getValue() ? 4 : original;
    }

    @ModifyReturnValue(method = "getPassengerAttachmentPoint", at = @At("RETURN"))
    private Vec3 mite$raftSeat(Vec3 original, Entity passenger, EntityDimensions dimensions, float scale) {
        if (getVariant() != FourPersonRaft.TYPE.getValue()) return original;
        int seat = getPassengers().indexOf(passenger);
        double side = (seat % 2 == 0 ? 1 : -1) * FourPersonRaft.HULL_CENTER / 16.0;
        double forward = seat < 2 ? 0.5 : -0.5;
        return new Vec3(side, original.y, forward).yRot(-getYRot() * (float)(Math.PI / 180.0));
    }
}
