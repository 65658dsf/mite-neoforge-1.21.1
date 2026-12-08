package io.github.ningmeng123.mite.combat;

import io.github.ningmeng123.mite.enchantment.EnduranceActions;
import io.github.ningmeng123.mite.enchantment.R196Enchantments;
import io.github.ningmeng123.mite.item.EquipmentDurability;
import io.github.ningmeng123.mite.item.SpearItem;
import io.github.ningmeng123.mite.item.SpearMaterial;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;

/** Both attacks trace a single block-clipped line on the server. @author NingMeng123 */
public final class SpearCombat {
    public static final double SURVIVAL_REACH = 4.5;
    private static final Map<LivingEntity, Map<UUID, Long>> CONTACTS = new WeakHashMap<>();
    private SpearCombat() {}

    public static boolean beginJab(Player player) {
        var item = player.getMainHandItem().getItem();
        if (!(item instanceof SpearItem) || !player.isAlive() || player.isSpectator() || player.isUsingItem()
                || player.getAttackStrengthScale(.5F) < 1F) return false;
        player.resetAttackStrengthTicker();
        return true;
    }

    public static void jab(ServerPlayer player) {
        if (!beginJab(player)) return;
        ItemStack stack = player.getMainHandItem();
        Vec3 look = player.getLookAngle();
        EnduranceActions.melee(player);
        var victims = targets(player, look);
        int lunge = R196Enchantments.level(stack, player.level(), "lunge");
        if (lunge > 0 && !player.isPassenger() && !player.isInWater() && !player.isFallFlying()
                && (player.isCreative() || player.getFoodData().getFoodLevel() >= 7)) {
            player.addDeltaMovement(look.multiply(1, 0, 1).scale(.458 * lunge));
            player.hurtMarked = true;
            player.causeFoodExhaustion(4F * lunge);
            stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        }
        player.level().playSound(null, player, SoundEvents.PLAYER_ATTACK_SWEEP, player.getSoundSource(), .7F, 1.3F);
        for (LivingEntity victim : victims) {
            if (stack.isEmpty()) break;
            strike(player, stack, victim, (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE), look, true, false);
        }
    }

    public static void charge(LivingEntity owner, ItemStack stack, SpearMaterial material, int elapsed) {
        if (!(owner.level() instanceof ServerLevel) || stack != owner.getMainHandItem() || !owner.isAlive() || owner.isSpectator()) return;
        if (elapsed == 0) CONTACTS.remove(owner);
        int active = elapsed - material.windup;
        if (active < 0 || active >= material.damageTicks) return;
        if (owner instanceof Mob mob && mob.getTarget() != null) mob.lookAt(mob.getTarget(), 30, 30);
        Vec3 direction = owner.getLookAngle();
        long now = owner.level().getGameTime();
        var contacts = CONTACTS.computeIfAbsent(owner, entity -> new HashMap<>());
        contacts.values().removeIf(time -> now - time >= 10);
        double speed = motion(owner).dot(direction);
        double thresholdScale = owner instanceof Player ? 1 : .2;
        for (LivingEntity victim : targets(owner, direction)) {
            if (stack.isEmpty()) break;
            if (contacts.containsKey(victim.getUUID())) continue;
            double closing = Math.max(0, speed - motion(victim).dot(direction));
            boolean knockback = active < material.knockbackTicks && speed >= 5.1 * thresholdScale;
            boolean dismount = active < material.dismountTicks && speed >= material.dismountSpeed * thresholdScale;
            if (closing < 4.6 * thresholdScale && !knockback && !dismount) continue;
            float damage = closing >= 4.6 * thresholdScale
                    ? (float) owner.getAttributeValue(Attributes.ATTACK_DAMAGE) + (float) Math.floor(closing * material.velocityDamage) : 0;
            if (strike(owner, stack, victim, damage, direction, knockback, dismount)) contacts.put(victim.getUUID(), now);
        }
    }

    private static Vec3 motion(Entity entity) {
        Entity vehicle = entity.getRootVehicle();
        Vec3 velocity = vehicle.getKnownMovement();
        // Grounded mobs retain a downward gravity term in 1.21.1 even when standing still.
        if (vehicle.onGround() && velocity.y < 0) velocity = new Vec3(velocity.x, 0, velocity.z);
        return velocity.scale(20);
    }

    private static List<LivingEntity> targets(LivingEntity owner, Vec3 look) {
        Player player = owner instanceof Player p ? p : null;
        double min = player == null ? 1 : 2;
        double max = player == null ? SURVIVAL_REACH / 2 : SourcePlayerReach.sourceMeleeReach(player, owner);
        if (max <= min) return List.of();
        Vec3 eye = owner.getEyePosition();
        Vec3 start = eye.add(look.scale(min));
        Vec3 end = owner.level().clip(new ClipContext(eye, eye.add(look.scale(max)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, owner)).getLocation();
        if (eye.distanceToSqr(end) <= min * min) return List.of();
        return owner.level().getEntitiesOfClass(LivingEntity.class, new AABB(start, end).inflate(.125), target -> {
            if (!target.isAlive() || !target.isPickable() || target.isSpectator() || owner.isPassengerOfSameVehicle(target)
                    || owner.isAlliedTo(target) || !owner.canAttack(target)) return false;
            if (target instanceof Player other && (other.isCreative() || player != null && !player.canHarmPlayer(other))) return false;
            var bounds = target.getBoundingBox().inflate(.125);
            return bounds.contains(start) || bounds.clip(start, end).isPresent();
        });
    }

    private static boolean strike(LivingEntity owner, ItemStack stack, LivingEntity target, float damage, Vec3 look,
            boolean knockback, boolean dismount) {
        ServerLevel level = (ServerLevel) owner.level();
        Player player = owner instanceof Player p ? p : null;
        if (player != null && NeoForge.EVENT_BUS.post(new AttackEntityEvent(player, target)).isCanceled()) return false;
        DamageSource source = player != null ? level.damageSources().playerAttack(player) : level.damageSources().mobAttack(owner);
        if (target.isInvulnerableTo(source)) return false;
        if (damage > 0) {
            float amount = EnchantmentHelper.modifyDamage(level, stack, target, source,
                    player == null ? damage : SourcePlayerCombat.meleeDamage(player, damage));
            boolean hit = player == null ? target.hurt(source, amount)
                    : SourcePlayerCombat.primaryHit(player, target, source, amount, () -> target.hurt(source, amount));
            if (!hit) return false;
            EnchantmentHelper.doPostAttackEffects(level, target, source);
            EquipmentDurability.postHurtEnemy(stack, owner);
        }
        if (knockback) {
            target.knockback(.4, -look.x, -look.z);
            target.hurtMarked = true;
        }
        if (dismount && target.isPassenger()) target.stopRiding();
        return true;
    }
}
