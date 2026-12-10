package io.github.ningmeng123.mite.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;

/** Activation affects AI ticks only; it never writes NoAI or changes an entity's despawn policy. @author NingMeng123 */
public final class HostileAiRange {
    public static final int RADIUS = 25;
    private HostileAiRange() {}

    public static boolean sleeping(Mob mob) {
        if (!(mob.level() instanceof ServerLevel level) || !(mob instanceof Enemy || MonsterHunting.monster(mob))) return false;
        if (playerTarget(mob, mob.getTarget())) return false;
        for (Player player : level.players()) {
            if (player.isAlive() && !player.isSpectator() && mob.distanceToSqr(player) <= RADIUS * RADIUS) return false;
        }
        var brain = mob.getBrain();
        if (brain.hasMemoryValue(MemoryModuleType.ATTACK_TARGET)
                && playerTarget(mob, brain.getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null))) return false;
        if (mob instanceof WitherBoss wither) {
            for (int head = 0; head < 3; head++) {
                int id = wither.getAlternativeTarget(head);
                if (id != 0 && level.getEntity(id) instanceof Player p && playerTarget(mob, p)) return false;
            }
        }
        if (mob instanceof EnderDragon dragon) {
            var phase = dragon.getPhaseManager().getCurrentPhase().getPhase();
            if (phase == EnderDragonPhase.STRAFE_PLAYER || phase == EnderDragonPhase.CHARGING_PLAYER
                    || phase == EnderDragonPhase.DYING) return false;
        }
        return true;
    }

    private static boolean playerTarget(Mob mob, LivingEntity target) {
        if (target == null || !target.isAlive() || target.level() != mob.level()) return false;
        if (target instanceof Player p) return !p.isSpectator();
        return target.getFirstPassenger() instanceof Player rider && rider.isAlive() && !rider.isSpectator();
    }
}
