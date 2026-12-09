package io.github.ningmeng123.mite.client;

import io.github.ningmeng123.mite.entity.FourPersonRaft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import traben.entity_model_features.models.parts.EMFModelPartVanilla;

/** Both palms and the shaft use the same two grip points in player-model pixels. @author NingMeng123 */
public final class RaftRowingAnimation {
    private static final float PLAYER_RENDER_SCALE = 0.9375F;
    private static final double PALM_REACH = 9;

    private RaftRowingAnimation() {}

    public static Boat riddenRaft(LivingEntity rider) {
        return rider instanceof AbstractClientPlayer && rider.getVehicle() instanceof Boat boat
                && boat.getVariant() == FourPersonRaft.TYPE.getValue() ? boat : null;
    }

    private record Grips(Vec3 inner, Vec3 outer) {}

    private static Grips grips(Boat raft, int seat, float partial) {
        int channel = seat % 2;
        // When a side has no rower, the occupied side also supplies that steering stroke.
        int opposite = 1 - channel;
        if (!raft.getPaddleState(channel) && raft.getPaddleState(opposite) && !hasRower(raft, opposite)) {
            channel = opposite;
        }
        float phase = raft.getRowingTime(channel, partial);
        float sweep = Mth.cos(phase);
        float dip = Mth.sin(phase);
        int side = FourPersonRaft.seatSide(seat);
        Vec3 inner = palm(-side, side * 8.5, 0.8 - 2.4 * dip, -6.8 - 1.8 * sweep);
        Vec3 outer = palm(side, side * (4.4 - 1.8 * dip), 6.5 + 2.5 * dip, -5.0 - 5.0 * sweep);
        return new Grips(inner, outer);
    }

    private static boolean hasRower(Boat raft, int side) {
        var passengers = raft.getPassengers();
        for (int seat = side; seat < passengers.size(); seat += 2) {
            if (passengers.get(seat) instanceof AbstractClientPlayer) return true;
        }
        return false;
    }

    private static Vec3 palm(int shoulderSide, double x, double y, double z) {
        return new Vec3(x, y, z).normalize().scale(PALM_REACH).add(shoulderSide * 5, 2, 0);
    }

    public static void poseArms(PlayerModel<?> model, LivingEntity player, Boat raft, float partial) {
        int seat = raft.getPassengers().indexOf(player);
        if (seat < 0 || seat >= FourPersonRaft.SEATS) return;
        if (OptionalMods.EMF) EmfRig.animate(model);
        Grips grips = grips(raft, seat, partial);
        boolean leftSeat = FourPersonRaft.seatSide(seat) > 0;
        aimArm(model.leftArm, 5, leftSeat ? grips.outer : grips.inner);
        aimArm(model.rightArm, -5, leftSeat ? grips.inner : grips.outer);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightSleeve.copyFrom(model.rightArm);
    }

    private static final class OptionalMods {
        static final boolean EMF = ModList.get().isLoaded("entity_model_features");
    }

    private static final class EmfRig {
        static void animate(PlayerModel<?> model) {
            if (model.leftArm instanceof EMFModelPartVanilla arm) {
                // EMF normally runs the pack and its animation hooks on the first part draw.
                // Evaluate them in this render pass before setting the final grips. EMF caches that evaluation.
                arm.getRoot().animate();
            }
        }
    }

    private static void aimArm(ModelPart arm, int shoulderX, Vec3 palm) {
        Vec3 direction = palm.subtract(shoulderX, 2, 0);
        arm.setPos(shoulderX, 2, 0);
        arm.setRotation((float)Math.asin(direction.z / PALM_REACH), 0,
                (float)Math.atan2(-direction.x, direction.y));
    }

    static void posePaddle(ModelPart paddle, Boat raft, int seat, float partial) {
        var passengers = raft.getPassengers();
        int side = FourPersonRaft.seatSide(seat);
        if (seat >= passengers.size() || !(passengers.get(seat) instanceof AbstractClientPlayer player)) {
            paddle.setPos(FourPersonRaft.seatZ(seat) + 4, -7, side * 13);
            paddle.setRotation(-0.24F, (float)Math.atan2(-0.68, side * 0.74), 0);
            return;
        }

        Grips grips = grips(raft, seat, partial);
        Vec3 shaft = grips.outer.subtract(grips.inner);
        float scale = PLAYER_RENDER_SCALE * player.getScale();
        double riderY = raft.getPassengerRidingPosition(player).y - raft.getY() - player.getVehicleAttachmentPoint(raft).y;
        // Boat model +X is forward, +Z is left. Both models use +Y down.
        paddle.setPos((float)(FourPersonRaft.seatZ(seat) - scale * grips.inner.z),
                (float)((0.375 - riderY - 1.501 * scale) * 16 + scale * grips.inner.y),
                (float)(FourPersonRaft.seatX(seat) + scale * grips.inner.x));
        paddle.setRotation((float)-Math.atan2(shaft.y, shaft.horizontalDistance()),
                (float)Math.atan2(-shaft.z, shaft.x), 0);
    }
}
