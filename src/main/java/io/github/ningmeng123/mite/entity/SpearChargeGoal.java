package io.github.ningmeng123.mite.entity;

import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.item.SpearItem;
import java.util.EnumSet;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** The front rider uses the mount's navigation for each pass. @author NingMeng123 */
@EventBusSubscriber(modid = Mite.MOD_ID)
public final class SpearChargeGoal extends Goal {
    private final Mob mob;
    private int retreat;
    private int passTicks;
    private Vec3 passEnd = Vec3.ZERO;
    private SpearChargeGoal(Mob mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @SubscribeEvent public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide && event.getEntity() instanceof Mob mob
                && (mob instanceof Zombie || mob instanceof AbstractPiglin)
                && mob.goalSelector.getAvailableGoals().stream().noneMatch(goal -> goal.getGoal() instanceof SpearChargeGoal))
            mob.goalSelector.addGoal(1, new SpearChargeGoal(mob));
    }

    @Override public boolean canUse() {
        return mob.getMainHandItem().getItem() instanceof SpearItem && mob.getTarget() != null && mob.getTarget().isAlive();
    }
    @Override public boolean requiresUpdateEveryTick() { return true; }
    @Override public void start() { retreat = 0; passTicks = 0; mob.setAggressive(true); }
    @Override public void stop() {
        mob.stopUsingItem();
        mob.getNavigation().stop();
        mob.setAggressive(false);
    }
    @Override public void tick() {
        LivingEntity target = mob.getTarget();
        if (target == null || !(mob.getMainHandItem().getItem() instanceof SpearItem spear)) return;
        if (retreat > 0) {
            retreat--;
            return;
        }
        mob.getLookControl().setLookAt(target, 90, 90);
        mob.lookAt(target, 90, 90);
        if (!mob.isUsingItem()) mob.startUsingItem(InteractionHand.MAIN_HAND);
        double chargeSpeed = mob.getVehicle() instanceof CamelHusk ? 4.0 : 1.4;
        Vec3 toTarget = target.position().subtract(mob.getRootVehicle().position());
        if (passTicks == 0 && toTarget.horizontalDistanceSqr() < 36 && Math.abs(toTarget.y) < 2
                && mob.getSensing().hasLineOfSight(target)) {
            // The path navigator stops short of occupied cells. Steer through the final metres of a visible pass.
            passEnd = target.position().add(toTarget.multiply(1, 0, 1).normalize().scale(3));
            mob.getNavigation().stop();
            passTicks = 50;
        }
        if (passTicks > 0) {
            mob.getMoveControl().setWantedPosition(passEnd.x, passEnd.y, passEnd.z, chargeSpeed);
        } else if (mob.tickCount % 5 == 0 || mob.getNavigation().isDone()) {
            mob.getNavigation().moveTo(target, chargeSpeed);
        }
        if ((passTicks > 0 && --passTicks == 0) || mob.getTicksUsingItem() >= spear.material.knockbackTicks) {
            Vec3 away = mob.position().subtract(target.position()).multiply(1, 0, 1).normalize();
            Vec3 next = mob.position().add(away.scale(7));
            mob.stopUsingItem();
            mob.getNavigation().moveTo(next.x, mob.getY(), next.z, 2.1);
            retreat = 24;
        }
    }
}
