package io.github.ningmeng123.mite.entity.animal;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FollowFlockLeaderGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.AbstractFish;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.Vec3;

/** Fish avoid swimmers and flee faster while they remember an attacker. @author NingMeng123 */
public final class FishFleeGoal extends Goal {
    // Full forward input after LivingEntity's input damping, times the player's sprint-swim thrust.
    // Players and fish both retain 90% of their horizontal velocity in this swimming mode.
    private static final float PLAYER_SWIM_THRUST = 0.98F * 0.02F;
    private static final int SWIMMER_RANGE = 8;
    private static final int ATTACKER_RANGE = 32;
    private static final double[] TURNS = {0, Math.PI / 4, -Math.PI / 4, Math.PI / 2, -Math.PI / 2};
    private final AbstractFish fish;
    private LivingEntity threat;
    private boolean panicked;
    private Path path;
    private int nextSearchTick;
    private int hitTick;

    public interface Swimmer {
        void mite$setFleeThrust(float thrust);
    }

    private FishFleeGoal(AbstractFish fish) {
        this.fish = fish;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    static void install(AbstractFish fish) {
        for (var wrapped : fish.goalSelector.getAvailableGoals()) {
            if (wrapped.getGoal() instanceof FishFleeGoal) return;
            // The native school goal writes navigation without claiming its movement flag.
            if (wrapped.getGoal() instanceof FollowFlockLeaderGoal) wrapped.getGoal().setFlags(EnumSet.of(Flag.MOVE));
        }
        fish.goalSelector.addGoal(-1, new FishFleeGoal(fish));
    }

    @Override public boolean canUse() {
        if (!fish.isInWater()) return false;
        LivingEntity attacker = recentAttacker();
        LivingEntity candidate = attacker != null ? attacker : fish.level().getNearestPlayer(
                fish.getX(), fish.getY(), fish.getZ(), SWIMMER_RANGE,
                player -> player.isAlive() && !player.isSpectator() && player.isInWater());
        if (candidate == null) {
            threat = null;
            return false;
        }
        if (fish.tickCount < nextSearchTick && candidate == threat && panicked == (attacker != null)
                && hitTick == fish.getLastHurtByMobTimestamp()) return false;
        threat = candidate;
        panicked = attacker != null;
        hitTick = fish.getLastHurtByMobTimestamp();
        nextSearchTick = fish.tickCount + 8;
        path = findEscapePath();
        return path != null;
    }

    private Path findEscapePath() {
        Vec3 away = fish.position().subtract(threat.position()).multiply(1, 0, 1).normalize();
        if (away.lengthSqr() == 0) away = Vec3.directionFromRotation(0, fish.getYRot());
        // Score open water lanes before asking the navigator for a single path, including in shallow pools.
        Vec3 origin = fish.getBoundingBox().getCenter();
        BlockPos best = null;
        double bestDistance = origin.distanceToSqr(threat.position());
        for (double turn : TURNS) {
            Vec3 direction = away.yRot((float) turn);
            for (int step = 1; step <= 8; step++) {
                BlockPos pos = BlockPos.containing(origin.add(direction.scale(step)));
                if (!fish.level().getBlockState(pos).isPathfindable(PathComputationType.WATER)) break;
                double distance = Vec3.atCenterOf(pos).distanceToSqr(threat.position());
                if (distance > bestDistance && !pos.equals(fish.blockPosition())) {
                    best = pos;
                    bestDistance = distance;
                }
            }
            // Block-center rounding can otherwise make a diagonal appear longer than an open straight lane.
            if (turn == 0 && BlockPos.containing(origin.add(away.scale(8))).equals(best)) break;
        }
        Path candidate = best == null ? null : fish.getNavigation().createPath(best, 0);
        return candidate != null && candidate.canReach() ? candidate : null;
    }

    @Override public void start() {
        ((Swimmer)fish).mite$setFleeThrust(PLAYER_SWIM_THRUST * (panicked ? 0.95F : 0.80F));
        fish.getNavigation().moveTo(path, 2.0);
    }

    @Override public void tick() {
        // Extend a live route before the move controller brakes at the last waypoint.
        if (fish.tickCount < nextSearchTick || Vec3.atCenterOf(path.getTarget()).distanceToSqr(fish.position()) > 4) return;
        nextSearchTick = fish.tickCount + 8;
        Path extension = findEscapePath();
        if (extension != null && !extension.getTarget().equals(path.getTarget())) {
            path = extension;
            fish.getNavigation().moveTo(path, 2.0);
        }
    }

    @Override public boolean canContinueToUse() {
        if (!fish.isInWater() || fish.getNavigation().isDone()) return false;
        LivingEntity attacker = recentAttacker();
        if (panicked) {
            if (attacker != threat || fish.getLastHurtByMobTimestamp() != hitTick) return false;
        } else if (attacker != null || !threat.isAlive() || threat.level() != fish.level() || threat.isSpectator() || !threat.isInWater()
                || fish.distanceToSqr(threat) >= SWIMMER_RANGE * SWIMMER_RANGE) {
            return false;
        }
        // Pick another lane if the threat swims around the fish and cuts off its escape.
        Vec3 remaining = Vec3.atCenterOf(path.getTarget()).subtract(fish.position());
        Vec3 away = fish.position().subtract(threat.position());
        return remaining.x * away.x + remaining.z * away.z >= 0;
    }

    private LivingEntity recentAttacker() {
        LivingEntity attacker = fish.getLastHurtByMob();
        return attacker != null && attacker.isAlive() && !attacker.isSpectator() && attacker.level() == fish.level()
                && fish.distanceToSqr(attacker) <= ATTACKER_RANGE * ATTACKER_RANGE ? attacker : null;
    }

    @Override public void stop() {
        ((Swimmer)fish).mite$setFleeThrust(0);
        fish.getNavigation().stop();
        path = null;
        threat = null;
    }
}
