package io.github.ningmeng123.mite.entity.animal;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.FollowFlockLeaderGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.AbstractFish;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.Vec3;

/** A struck fish swims away through connected water before resuming its school. @author NingMeng123 */
public final class FishFleeGoal extends Goal {
    private static final double[] TURNS = {0, Math.PI / 4, -Math.PI / 4, Math.PI / 2, -Math.PI / 2};
    private final AbstractFish fish;
    private Path path;
    private int nextSearchTick;
    private int hitTick;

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
        var attacker = fish.getLastHurtByMob();
        if (attacker == null || !attacker.isAlive() || !fish.isInWater() || fish.distanceToSqr(attacker) > 32 * 32) return false;
        if (fish.tickCount < nextSearchTick && hitTick == fish.getLastHurtByMobTimestamp()) return false;
        hitTick = fish.getLastHurtByMobTimestamp();
        nextSearchTick = fish.tickCount + 8;
        Vec3 away = fish.position().subtract(attacker.position()).multiply(1, 0, 1).normalize();
        if (away.lengthSqr() == 0) away = Vec3.directionFromRotation(0, fish.getYRot());
        // Score open water lanes before asking the navigator for a single path, including in shallow pools.
        Vec3 origin = fish.position();
        BlockPos best = null;
        double bestDistance = origin.distanceToSqr(attacker.position());
        for (double turn : TURNS) {
            Vec3 direction = away.yRot((float) turn);
            for (int step = 1; step <= 8; step++) {
                BlockPos pos = BlockPos.containing(origin.add(direction.scale(step)));
                if (!fish.level().getBlockState(pos).isPathfindable(PathComputationType.WATER)) break;
                double distance = Vec3.atCenterOf(pos).distanceToSqr(attacker.position());
                if (distance > bestDistance && !pos.equals(fish.blockPosition())) {
                    best = pos;
                    bestDistance = distance;
                }
            }
        }
        path = best == null ? null : fish.getNavigation().createPath(best, 0);
        return path != null && path.canReach();
    }

    @Override public void start() {
        fish.getNavigation().moveTo(path, 2.0);
    }

    @Override public boolean canContinueToUse() {
        return fish.getLastHurtByMob() != null && fish.getLastHurtByMobTimestamp() == hitTick
                && fish.isInWater() && !fish.getNavigation().isDone();
    }

    @Override public void stop() {
        fish.getNavigation().stop();
        path = null;
    }
}
