package io.github.ningmeng123.mite.entity;

import io.github.ningmeng123.mite.config.MiteConfig;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.pathfinder.Path;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Outside the active player cubes only route selection and movement run. @author NingMeng123 */
public final class DistantPursuit {
    public static final int INTERVAL = 60;
    public interface Access { boolean mite$distantNavigation(); }

    private final PathNavigation originalNavigation;
    private final PathNavigation navigation;
    private final boolean independentFlight;
    private int following = -1;
    private boolean awaitingHint;
    // A failed hidden probe has no locked target. Keep its identity separate from following.
    private int failedPlayerId, failedTargetId, hiddenFailures;
    private long retryAt;

    public DistantPursuit(Mob mob) {
        originalNavigation = mob.getNavigation();
        independentFlight = !mob.isPassenger() && (mob instanceof Bat || mob instanceof FlyingMob || mob instanceof Vex)
                && !(originalNavigation instanceof FlyingPathNavigation);
        navigation = independentFlight ? new FlyingPathNavigation(mob, mob.level()) : originalNavigation;
        Player player = HostileAiRange.pursuedPlayer(mob);
        if (player != null) following = player.getId();
        else if (mob.getControlledVehicle() == null) navigation.stop();
    }

    public boolean usesNavigationOf(Mob mob) {
        return originalNavigation == mob.getNavigation() && !(independentFlight && mob.isPassenger());
    }

    public void tick(Mob mob) {
        Player locked = HostileAiRange.pursuedPlayer(mob);
        if (locked == null || locked.getId() != following) {
            if (following != -1) navigation.stop();
            following = -1;
            awaitingHint = false;
        }
        if (Math.floorMod(mob.level().getGameTime() + mob.getId(), INTERVAL) == 0) {
            chooseRoute(mob, locked);
        }
        if (awaitingHint && mob instanceof PathfinderMob walker && mob.getTarget() instanceof Player player) {
            Path hint = MeleePursuitPaths.takeDistantHint(walker, player);
            if (hint != null) {
                hiddenFailures = 0;
                navigation.moveTo(hint, 1);
                awaitingHint = false;
            }
        }
    }

    /** Flying species with goal-driven steering still follow collision-checked aerial waypoints. */
    public boolean tickFlight(Mob mob) {
        if (!independentFlight) return false;
        if (!navigation.isDone()) {
            navigation.tick();
            Path path = navigation.getPath();
            if (path != null && !path.isDone()) {
                if (mob instanceof Bat || mob instanceof Phantom) {
                    if (mob instanceof Bat bat && bat.isResting()) bat.setResting(false);
                    Vec3 direction = path.getNextEntityPos(mob).subtract(mob.position()).normalize();
                    mob.setDeltaMovement(mob.getDeltaMovement().lerp(direction.scale(.45), .15));
                } else mob.getMoveControl().tick();
            }
        }
        return true;
    }

    private void chooseRoute(Mob mob, @Nullable Player locked) {
        double range = Math.max(mob.getType().getCategory().getDespawnDistance(), SourceMonsterTargeting.effectiveRange(mob));
        double continuing = ClientPursuitHints.continuingRange(mob, range);
        if (locked != null && (!SourceMonsterTargeting.suitable(mob, locked) || mob.distanceToSqr(locked) > continuing * continuing)) {
            forget(mob, locked);
            locked = null;
        }
        Player player = locked;
        if (player == null) {
            // Losing a night target in daylight does not let a spider switch to a new player.
            if (!HostileAiRange.usesGenericPursuit(mob)) return;
            player = ((ServerLevel)mob.level()).getNearestPlayer(mob.getX(), mob.getY(), mob.getZ(), range,
                    candidate -> candidate instanceof Player nearby && SourceMonsterTargeting.suitable(mob, nearby));
            if (player == null) {
                hiddenFailures = 0;
                return;
            }
        }
        LivingEntity target = SourceMonsterTargeting.mountedTarget(player);
        if (!SourceMonsterTargeting.suitable(mob, target)) {
            hiddenFailures = 0;
            return;
        }
        boolean visible = mob.hasLineOfSight(player);
        // Keep checking sight every pulse. Only skip expensive hidden route searches.
        boolean backoff = !visible && MiteConfig.pursuitSearchBudgetEnabled();
        if (!backoff || player.getId() != failedPlayerId || target.getId() != failedTargetId) {
            hiddenFailures = 0;
        } else if (hiddenFailures > 0 && mob.level().getGameTime() < retryAt) {
            return;
        }
        if (locked == null && visible && !acquire(mob, target, player)) return;

        boolean previouslyRequested = awaitingHint && following == player.getId();
        following = player.getId();
        awaitingHint = false;
        if (mob instanceof PathfinderMob walker && ClientPursuitHints.supported(walker, target)
                && ClientPursuitHints.admit(walker, target)) {
            if (!visible && previouslyRequested && navigation.isDone()) {
                forget(mob, player);
                return;
            }
            if (!previouslyRequested || ClientPursuitHints.extended(walker, target)) {
                ClientPursuitHints.requestWhileSearching(walker, target);
                awaitingHint = true;
                return;
            }
        }
        Path path;
        try {
            path = mob instanceof PathfinderMob walker
                    ? PathSearchBudget.synchronous(walker, () -> navigation.createPath(target, 1))
                    : navigation.createPath(target, 1);
        } catch (AsyncMeleePursuit.Pending busy) {
            return;
        }
        if (path == null || path.getNodeCount() < 2 || !path.canReach() && !visible) {
            if (backoff) {
                failedPlayerId = player.getId();
                failedTargetId = target.getId();
                hiddenFailures = Math.min(3, hiddenFailures + 1);
                retryAt = mob.level().getGameTime() + (INTERVAL << (hiddenFailures - 1));
            }
            if (!visible && locked != null) forget(mob, player);
            return;
        }
        hiddenFailures = 0;
        if (locked == null && !visible && !acquire(mob, target, player)) return;
        if (navigation.moveTo(path, 1) && mob instanceof PathfinderMob walker)
            ClientPursuitHints.followingDistantRoute(walker, target, path);
    }

    static boolean acquire(Mob mob, LivingEntity target, Player player) {
        var brain = mob.getBrain();
        if (brain.checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED)) {
            var change = CommonHooks.onLivingChangeTarget(mob, target, LivingChangeTargetEvent.LivingTargetType.BEHAVIOR_TARGET);
            if (!change.isCanceled()) brain.setMemory(MemoryModuleType.ATTACK_TARGET, change.getNewAboutToBeSetTarget());
        } else mob.setTarget(target);
        return HostileAiRange.pursuedPlayer(mob) == player;
    }

    private void forget(Mob mob, Player player) {
        if (HostileAiRange.playerOf(mob, mob.getTarget()) == player) mob.setTarget(null);
        var brain = mob.getBrain();
        if (brain.hasMemoryValue(MemoryModuleType.ATTACK_TARGET)
                && HostileAiRange.playerOf(mob, brain.getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null)) == player)
            brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
        navigation.stop();
        following = -1;
        awaitingHint = false;
    }
}
