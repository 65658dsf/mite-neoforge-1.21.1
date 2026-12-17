package io.github.ningmeng123.mite.entity;

import io.github.ningmeng123.mite.api.MiteExtensions;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;

/** Range is measured from each live player in the mob's dimension. @author NingMeng123 */
public final class HostileAiRange {
    public static final int HALF_EXTENT = 25;
    private HostileAiRange() {}

    static boolean hostile(Mob mob) {
        if (mob instanceof AbstractHorse && !(mob instanceof Enemy) || mob.getType() == EntityType.BAT) return false;
        return mob instanceof Enemy || MonsterHunting.monster(mob);
    }

    // Both the nearby scan and distant AI replacement must leave conditional targeting
    // to the species. Its own goals and brain also advance anger and pacification timers.
    private static boolean hasConditionalTargeting(Mob mob) {
        if (mob instanceof NeutralMob) {
            if (mob instanceof R196Wolf wolf && wolf.miteKind() == MobKind.HELLHOUND) return false;
            return !MiteExtensions.policy().alwaysHostileVariant(mob);
        }
        return mob instanceof Piglin || mob instanceof Hoglin || mob instanceof Warden
                || mob instanceof Spider spider && NativeArachnidEvents.peacefulHere(spider);
    }

    static boolean usesGenericPursuit(Mob mob) {
        return hostile(mob) && !hasConditionalTargeting(mob);
    }

    /** Shared by saved targets, sleep interruptions and automated player defenses. */
    public static boolean threatensPlayer(Mob mob, Player player) {
        if (mob.getTarget() == player || usesGenericPursuit(mob)) return true;
        if (mob instanceof NeutralMob neutral) return neutral.isAngryAt(player);
        return mob instanceof Piglin piglin && piglin.getBrain().isMemoryValue(MemoryModuleType.ANGRY_AT, player.getUUID());
    }

    public static boolean inside(Mob mob, Player player) {
        return player.level() == mob.level() && withinCube(player.getX() - mob.getX(), player.getY() - mob.getY(),
                player.getZ() - mob.getZ(), HALF_EXTENT);
    }

    static boolean withinCube(double dx, double dy, double dz, int halfExtent) {
        return Math.abs(dx) <= halfExtent && Math.abs(dy) <= halfExtent && Math.abs(dz) <= halfExtent;
    }

    /** Supplement short native senses at the vertical faces and corners; a visible eligible player is required. */
    public static void acquireInCube(Mob mob) {
        if (!(mob.level() instanceof ServerLevel level) || (mob.tickCount + mob.getId()) % 10 != 0
                || mob.getTarget() != null || !usesGenericPursuit(mob) || mob.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET)
                || pursuedPlayer(mob) != null) return;
        Player nearest = null;
        double best = Double.POSITIVE_INFINITY;
        for (Player player : level.players()) {
            if (!inside(mob, player) || !SourceMonsterTargeting.suitable(mob, player)) continue;
            double distance = mob.distanceToSqr(player);
            if (distance >= best || !mob.hasLineOfSight(player)) continue;
            LivingEntity target = SourceMonsterTargeting.mountedTarget(player);
            if (!SourceMonsterTargeting.suitable(mob, target)) continue;
            nearest = player;
            best = distance;
        }
        if (nearest != null) DistantPursuit.acquire(mob, SourceMonsterTargeting.mountedTarget(nearest), nearest);
    }

    /** True when ordinary goals are paused and only distant pursuit should run. */
    public static boolean sleeping(Mob mob) {
        if (!(mob.level() instanceof ServerLevel level) || !hostile(mob)) return false;
        Player target = playerOf(mob, mob.getTarget());
        if (target != null && inside(mob, target)) return false;
        for (Player player : level.players()) {
            if (player.isAlive() && !player.isSpectator() && inside(mob, player)) return false;
        }
        // A spider can keep following its night target at dawn, even outside the active cube.
        if (hasConditionalTargeting(mob)) return mob instanceof Spider && target != null;
        // The flight to the exit portal completes the dragon's death sequence.
        return !(mob instanceof EnderDragon dragon && dragon.getPhaseManager().getCurrentPhase().getPhase() == EnderDragonPhase.DYING);
    }

    @Nullable static Player playerOrRider(Entity target) {
        return target instanceof Player direct ? direct : target.getFirstPassenger() instanceof Player rider ? rider : null;
    }

    @Nullable static Player playerOf(Mob mob, @Nullable Entity target) {
        if (target == null || !target.isAlive() || target.level() != mob.level()) return null;
        Player player = playerOrRider(target);
        return player != null && player.isAlive() && !player.isSpectator() && !player.isCreative() ? player : null;
    }

    @Nullable static Player pursuedPlayer(Mob mob) {
        Player player = playerOf(mob, mob.getTarget());
        if (player != null) return player;
        var brain = mob.getBrain();
        if (brain.hasMemoryValue(MemoryModuleType.ATTACK_TARGET)) {
            LivingEntity memory = brain.getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
            player = playerOf(mob, memory);
            if (player != null) return player;
        }
        if (mob instanceof WitherBoss wither) {
            for (int head = 0; head < 3; head++) {
                int id = wither.getAlternativeTarget(head);
                if (id != 0 && (player = playerOf(mob, mob.level().getEntity(id))) != null) return player;
            }
        }
        return null;
    }
}
