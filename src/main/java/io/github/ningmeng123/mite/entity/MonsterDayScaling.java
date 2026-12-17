package io.github.ningmeng123.mite.entity;

import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.api.MiteExtensions;
import io.github.ningmeng123.mite.combat.SourcePlayerCombat;
import io.github.ningmeng123.mite.config.MiteConfig;
import io.github.ningmeng123.mite.rules.MonsterGrowthRules;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Calendar health and attack growth shared by native and MITE monsters. @author NingMeng123 */
@EventBusSubscriber(modid = Mite.MOD_ID)
public final class MonsterDayScaling {
    public static final String DATA_KEY = "mite:day_scaling";
    public static final ResourceLocation HEALTH_MODIFIER = ResourceLocation.fromNamespaceAndPath(Mite.MOD_ID, "day_health_scaling");
    private static long nextFormulaWarning = Long.MIN_VALUE;
    private MonsterDayScaling() {}

    /** Native parents also cover the R196 variants and magma cubes. */
    private static boolean exemptFromCalendar(Mob mob) {
        return mob instanceof Bat || mob instanceof Slime || mob instanceof Silverfish;
    }

    public static boolean handles(Mob mob) {
        return !exemptFromCalendar(mob) && supportsDamageScaling(mob);
    }

    /** A fixed birth bonus can still apply to a monster exempt from calendar growth. */
    static boolean supportsDamageScaling(Mob mob) {
        var type = mob.getType();
        return type != EntityType.ENDER_DRAGON && type != EntityType.WITHER && isMonster(mob);
    }

    public static boolean isMonster(Mob mob) {
        return mob.getType().getCategory() == MobCategory.MONSTER
                || mob instanceof R196Mob source && source.miteKind() != null && source.miteKind().family() == MobKind.Family.BAT;
    }

    /** The live lunar calendar uses the overworld clock in every dimension. */
    public static long currentDay(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        return Math.max(0L, (overworld == null ? level : overworld).getDayTime()) / 24_000L + 1L;
    }

    /** Relative estimate for callers without a raw hit amount. */
    public static double attackMultiplier(Mob mob) {
        if (!supportsDamageScaling(mob) || !(mob.level() instanceof ServerLevel level) || !MiteExtensions.policy().scalesMonsterDamage(mob)) return 1D;
        if (exemptFromCalendar(mob)) return MonsterBirthScaling.multiplier(mob);
        var result = MonsterGrowthRules.relativeDamagePreview(currentDay(level), MiteConfig.monsterGrowthSettings(), damageGrowth());
        reportFallback(result);
        return result.value() * MonsterBirthScaling.multiplier(mob);
    }

    public static float scaledOwnedDamage(Mob attacker, float amount) {
        if (!(amount > 0F) || !Float.isFinite(amount) || !supportsDamageScaling(attacker) || !(attacker.level() instanceof ServerLevel level)
                || !MiteExtensions.policy().scalesMonsterDamage(attacker)) return amount;
        double damage = amount;
        if (!exemptFromCalendar(attacker)) {
            var result = MonsterGrowthRules.ownedDamagePreview(currentDay(level), amount, MiteConfig.monsterGrowthSettings(), damageGrowth());
            reportFallback(result);
            damage = result.value();
        }
        return (float)Math.min(Float.MAX_VALUE, damage * MonsterBirthScaling.multiplier(attacker));
    }

    /** The innate attribute is evaluated before the native weapon, equipment and effect modifiers. */
    public static double attackBase(Mob mob, double nativeBase) {
        if (!handles(mob) || !(mob.level() instanceof ServerLevel level) || !MiteExtensions.policy().scalesMonsterDamage(mob)) return nativeBase;
        var settings = MiteConfig.monsterGrowthSettings();
        double multiplier = PiglinBruteReinforcements.attributeMultiplier(mob);
        double initial = settings.damageBase() > 0D ? settings.damageBase() : nativeBase / multiplier;
        // Commands and saved NBT can supply a negative base that equipment later offsets.
        if (initial < 0D || !Double.isFinite(initial)) return nativeBase;
        var result = MonsterGrowthRules.damagePreview(currentDay(level), initial, settings, damageGrowth());
        reportFallback(result);
        return result.value() * multiplier;
    }

    private static double damageGrowth() {
        return MiteConfig.monsterGrowthMultiplier() * MiteConfig.monsterDamageGrowthMultiplier();
    }

    private static void reportFallback(MonsterGrowthRules.Result result) {
        if (!result.fallback()) return;
        long now = System.nanoTime();
        if (now < nextFormulaWarning) return;
        nextFormulaWarning = now + 60_000_000_000L;
        Mite.LOGGER.warn("A monster growth formula failed for its actual runtime inputs or exceeded the blood-moon evaluation budget; using the safe default formula. Check the monster growth settings.");
    }

    /** A unique multiplier composes with equipment/leader attributes without compounding on refresh or load. */
    public static void refresh(Mob mob) {
        if (!mob.isAlive() || !(mob.level() instanceof ServerLevel level)) return;
        var attribute = mob.getAttribute(Attributes.MAX_HEALTH);
        boolean monster = isMonster(mob);
        if (exemptFromCalendar(mob) || (!monster && !(mob instanceof Enemy))) {
            // Old saves combine calendar growth and the fixed birth bonus in the same modifier.
            double bonus = monster ? MonsterBirthScaling.multiplier(mob) - 1D : 0D;
            if (attribute != null) updateHealthModifier(mob, attribute, bonus);
            mob.getPersistentData().remove(DATA_KEY);
            return;
        }
        if (attribute == null) return;
        long day = currentDay(level);
        var unscaled = new AttributeInstance(attribute.getAttribute(), ignored -> {});
        unscaled.replaceFrom(attribute);
        unscaled.removeModifier(HEALTH_MODIFIER);
        double baseHealth=unscaled.getValue();
        if (!(baseHealth > 0D) || !Double.isFinite(baseHealth)) return;
        double growth=MiteConfig.monsterGrowthMultiplier() * MiteConfig.monsterHealthGrowthMultiplier();
        double multiplier = PiglinBruteReinforcements.attributeMultiplier(mob);
        var growthResult = MonsterGrowthRules.healthPreview(day, baseHealth / multiplier, mob instanceof AbstractSkeleton,
                MiteConfig.monsterGrowthSettings(), growth);
        reportFallback(growthResult);
        // Current health, its saved value and its network field are floats. Keep overflow finite.
        double scaledHealth = growthResult.value() * multiplier * MonsterBirthScaling.multiplier(mob);
        double amount = Math.min(Float.MAX_VALUE, scaledHealth) / baseHealth - 1D;
        updateHealthModifier(mob, attribute, amount);
        CompoundTag saved = mob.getPersistentData().getCompound(DATA_KEY);
        if (saved.getInt("version") != 1 || saved.getLong("day") != day) {
            CompoundTag result = new CompoundTag();
            result.putInt("version", 1); result.putLong("day", day);
            mob.getPersistentData().put(DATA_KEY, result);
        }
    }

    private static void updateHealthModifier(Mob mob, AttributeInstance attribute, double amount) {
        var previous = attribute.getModifier(HEALTH_MODIFIER);
        if (amount == 0D ? previous != null : previous == null || previous.amount() != amount
                || previous.operation() != AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL) {
            float health = mob.getHealth(), maximum = mob.getMaxHealth();
            attribute.removeModifier(HEALTH_MODIFIER);
            if (amount != 0D) attribute.addPermanentModifier(new AttributeModifier(HEALTH_MODIFIER, amount,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            float next = mob.getMaxHealth();
            // Growth preserves injuries as a fraction; it never turns a wounded or explicitly configured mob full-health.
            if (next != maximum) mob.setHealth(Math.min(next, health / maximum * next));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void join(EntityJoinLevelEvent event) {
        if (!event.isCanceled() && event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof Mob mob) {
            MonsterBirthScaling.join(mob, level, event.loadedFromDisk());
            refresh(mob);
        }
    }

    @SubscribeEvent
    public static void tick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof Mob mob && !mob.level().isClientSide
                && Math.floorMod(mob.tickCount + mob.getId(), 20) == 0) refresh(mob);
    }

    /** Native melee already includes the grown body attribute, then the birth bonus scales the completed hit. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void damage(LivingIncomingDamageEvent event) {
        var source = event.getSource();
        float amount = event.getAmount();
        if (event.isCanceled() || !(amount > 0F) || !Float.isFinite(amount) || event.getEntity().level().isClientSide
                || source.is(DamageTypes.THORNS) || SourcePlayerCombat.isHandDamage(source)) return;
        var causingEntity = source.getEntity();
        var directEntity = source.getDirectEntity();
        if ((causingEntity == null || causingEntity == directEntity) && directEntity instanceof Projectile projectile)
            causingEntity = projectile.getOwner();
        if (!(causingEntity instanceof Mob attacker)) return;
        // Potions and breath clouds carry a monster owner, but their magic has a fixed potency.
        if (source.is(Tags.DamageTypes.IS_MAGIC)
                || directEntity == attacker && source.is(DamageTypes.MOB_ATTACK) && MonsterMeleeScaling.active(attacker)) {
            double multiplier = MonsterBirthScaling.damageMultiplier(attacker);
            if (multiplier != 1D) event.setAmount((float)Math.min(Float.MAX_VALUE, amount * multiplier));
        } else event.setAmount(scaledOwnedDamage(attacker, amount));
    }
}
