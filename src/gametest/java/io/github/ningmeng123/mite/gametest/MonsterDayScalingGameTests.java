package io.github.ningmeng123.mite.gametest;

import io.github.ningmeng123.mite.combat.SourcePlayerCombat;
import io.github.ningmeng123.mite.entity.MobKind;
import io.github.ningmeng123.mite.entity.MonsterDayScaling;
import io.github.ningmeng123.mite.entity.MonsterMeleeScaling;
import io.github.ningmeng123.mite.registry.MiteMobs;
import io.github.ningmeng123.mite.rules.MonsterGrowthRules;
import io.github.ningmeng123.mite.worldgen.BloodMoonInvasionData;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Calendar modifiers through native attributes, actual damage transactions and persisted entity lifecycles. @author NingMeng123 */
@GameTestHolder("mite")
@PrefixGameTestTemplate(false)
public final class MonsterDayScalingGameTests {
    private static final ResourceLocation HEALTH = ResourceLocation.fromNamespaceAndPath("mite", "day_health_scaling");
    private static final ResourceLocation LEADER = ResourceLocation.fromNamespaceAndPath("mite_test", "leader_health");
    private static final List<EquipmentSlot> ARMOR = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST,
            EquipmentSlot.LEGS, EquipmentSlot.FEET);

    private MonsterDayScalingGameTests() {}

    private static Mob mob(GameTestHelper helper, EntityType<?> type) {
        Mob mob = (Mob)type.create(helper.getLevel());
        if (mob == null) throw new AssertionError("Cannot construct native scaling fixture " + type);
        mob.moveTo(helper.absolutePos(new BlockPos(2, 3, 2)).getCenter());
        mob.setNoAi(true); mob.setNoGravity(true);
        return mob;
    }

    private static Mob cow(GameTestHelper helper) {
        Mob cow = mob(helper, EntityType.COW);
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200D); cow.setHealth(200F);
        return cow;
    }

    private static void set(GameTestHelper helper, long day) {
        long elapsed = Math.min(day - 1L, (Long.MAX_VALUE - 6_000L) / 24_000L);
        helper.getLevel().getServer().overworld().setDayTime(elapsed * 24_000L + 6_000L);
    }

    private static void close(GameTestHelper helper, double actual, double expected, String description) {
        helper.assertTrue(Math.abs(actual - expected) < 1E-4, description + ": " + actual + " vs " + expected);
    }

    private static void health(GameTestHelper helper, Mob mob, float maximum, float current) {
        close(helper, mob.getMaxHealth(), maximum, "Native maximum health");
        close(helper, mob.getHealth(), current, "Current health retains its intended proportion");
    }

    private static void modifier(GameTestHelper helper, Mob mob, double amount) {
        var attribute = mob.getAttribute(Attributes.MAX_HEALTH);
        var modifier = attribute.getModifier(HEALTH);
        helper.assertTrue(modifier != null, "The unique calendar health modifier exists");
        close(helper, modifier.amount(), amount, "Calendar multiplier amount");
        helper.assertValueEqual(modifier.operation(), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL,
                "Calendar health composes with native leader multipliers");
        helper.assertValueEqual(attribute.getModifiers().stream().filter(entry -> entry.id().equals(HEALTH)).count(), 1L,
                "Repeated updates cannot stack duplicate calendar modifiers");
    }

    private static void hit(GameTestHelper helper, Mob target, DamageSource source, float raw, float expected) {
        target.setHealth(target.getMaxHealth()); target.invulnerableTime = 0; target.setAbsorptionAmount(0F);
        float before = target.getHealth();
        helper.assertTrue(target.hurt(source, raw), "The actual native damage transaction is accepted: " + source);
        close(helper, before - target.getHealth(), expected, "Actual health loss for " + source);
    }

    /** Reconcile both native modifiers and last-equipment snapshots, without adding a fixture to the live world. */
    private static void equipment(LivingEntity entity) throws ReflectiveOperationException {
        Method method = LivingEntity.class.getDeclaredMethod("detectEquipmentUpdates");
        method.setAccessible(true); method.invoke(entity);
    }

    @GameTest(template = "empty")
    public static void freshMonstersStayFullAndDayRefreshPreservesWoundsWithoutStacking(GameTestHelper helper) {
        try (Progress ignored = new Progress(helper)) {
            set(helper, 1L);
            Mob brute = mob(helper, EntityType.PIGLIN_BRUTE);
            MonsterDayScaling.refresh(brute);
            health(helper, brute, 150F, 150F);
            close(helper, brute.getAttributeBaseValue(Attributes.ATTACK_DAMAGE), 20D, "Piglin brute innate attack");
            Mob monster = mob(helper, EntityType.ZOMBIE);
            MonsterDayScaling.refresh(monster); health(helper, monster, 20F, 20F);
            double attack = monster.getAttributeValue(Attributes.ATTACK_DAMAGE);
            set(helper, 33L);
            MonsterDayScaling.refresh(monster); health(helper, monster, 26.4F, 26.4F); modifier(helper, monster, .32D);
            monster.setHealth(13.2F);
            set(helper, 65L);
            MonsterDayScaling.refresh(monster); health(helper, monster, 32.8F, 16.4F); modifier(helper, monster, .64D);
            for (int count = 0; count < 20; count++) MonsterDayScaling.refresh(monster);
            health(helper, monster, 32.8F, 16.4F); modifier(helper, monster, .64D);
            close(helper, monster.getAttributeValue(Attributes.ATTACK_DAMAGE), attack, "Calendar damage is not also multiplied in ATTACK_DAMAGE");
            BloodMoonInvasionData.get(helper.getLevel()).restoreProgress(65L);
            set(helper, 1L);
            MonsterDayScaling.refresh(monster); health(helper, monster, 20F, 10F);
            helper.assertTrue(!monster.getAttribute(Attributes.MAX_HEALTH).hasModifier(HEALTH),
                    "Returning to day one removes the old growth modifier");
            helper.assertValueEqual(monster.getPersistentData().getCompound(MonsterDayScaling.DATA_KEY).getLong("day"), 1L,
                    "An existing mob follows the current clock even after the world recorded a later date");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void calendarModifierComposesWithLeaderAttributesAndNativeHealthCap(GameTestHelper helper) {
        try (Progress ignored = new Progress(helper)) {
            set(helper, 65L);
            Mob monster = mob(helper, EntityType.ZOMBIE);
            monster.getAttribute(Attributes.MAX_HEALTH).addPermanentModifier(new AttributeModifier(LEADER, 1.5D,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            monster.setHealth(25F);
            MonsterDayScaling.refresh(monster); health(helper, monster, 61.712F, 30.856F);
            helper.assertTrue(monster.getAttribute(Attributes.MAX_HEALTH).hasModifier(LEADER), "The independently installed leader modifier remains intact");
            helper.assertValueEqual(monster.getAttribute(Attributes.MAX_HEALTH).getModifiers().size(), 2,
                    "Leader and calendar growth remain distinct modifiers");
            set(helper, 3_000L);
            MonsterDayScaling.refresh(monster);
            float lateMaximum = monster.getMaxHealth();
            helper.assertTrue(lateMaximum > 1_000_000F, "Ordinary mobs grow beyond one million health");
            health(helper, monster, lateMaximum, lateMaximum / 2F);
            set(helper, Long.MAX_VALUE);
            MonsterDayScaling.refresh(monster); health(helper, monster, Float.MAX_VALUE, Float.MAX_VALUE / 2F);
            helper.assertTrue(Double.isFinite(monster.getAttributeValue(Attributes.MAX_HEALTH)), "Far-future dates respect the native maximum-health cap");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void nativeSaveReloadAndLegacyFirstJoinRecalculateHealthAtTheCurrentDay(GameTestHelper helper) {
        try (Progress ignored = new Progress(helper)) {
            set(helper, 65L);
            Mob original = mob(helper, EntityType.ZOMBIE); MonsterDayScaling.refresh(original); original.setHealth(14F);
            CompoundTag saved = new CompoundTag(); original.saveWithoutId(saved);
            saved.putString("id", BuiltInRegistries.ENTITY_TYPE.getKey(original.getType()).toString());
            Mob restored = (Mob)EntityType.loadEntityRecursive(saved, helper.getLevel(), Function.identity());
            helper.assertTrue(restored != null, "Native recursive loading reconstructs the saved monster");
            set(helper, 1L);
            for (boolean loaded : new boolean[]{true, false, true}) {
                MonsterDayScaling.join(new EntityJoinLevelEvent(restored, helper.getLevel(), loaded));
                health(helper, restored, 20F, 14F / 32.8F * 20F);
                helper.assertTrue(!restored.getAttribute(Attributes.MAX_HEALTH).hasModifier(HEALTH),
                        "Repeated joins discard the later day's saved modifier");
                close(helper, MonsterDayScaling.attackMultiplier(restored), 1D,
                        "After a clock rollback, a loaded mob attacks with the earlier day's damage");
            }
            set(helper, 65L);
            Mob legacy = mob(helper, EntityType.ZOMBIE); legacy.setHealth(5F);
            CompoundTag unscaled = new CompoundTag(); legacy.saveWithoutId(unscaled);
            Mob old = mob(helper, EntityType.ZOMBIE); old.load(unscaled);
            MonsterDayScaling.join(new EntityJoinLevelEvent(old, helper.getLevel(), true));
            health(helper, old, 32.8F, 8.2F);
            helper.assertTrue(old.getPersistentData().getCompound(MonsterDayScaling.DATA_KEY).getInt("version") > 0,
                    "First adoption of an old save writes a versioned day snapshot without healing it full");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void entityTickUpdatesExistingMonstersWhenTheCurrentDayChangesInBothDirections(GameTestHelper helper) {
        try (Progress ignored = new Progress(helper)) {
            set(helper, 1L);
            Mob monster = mob(helper, EntityType.ZOMBIE); MonsterDayScaling.refresh(monster); monster.setHealth(10F);
            for (long day : new long[]{65L, 1L}) {
                set(helper, day);
                int transitions = 0;
                float previous = monster.getMaxHealth();
                for (int tick = 0; tick < 20; tick++) {
                    monster.tickCount++;
                    NeoForge.EVENT_BUS.post(new EntityTickEvent.Post(monster));
                    if (monster.getMaxHealth() != previous) transitions++;
                    previous = monster.getMaxHealth();
                }
                if (day == 65L) {
                    health(helper, monster, 32.8F, 16.4F);
                    modifier(helper, monster, .64D);
                } else {
                    health(helper, monster, 20F, 10F);
                }
                helper.assertValueEqual(transitions, 1, "Each full native entity-post-tick window updates the existing mob once");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void batsSlimesAndSilverfishIgnoreCalendarHealthAndDamage(GameTestHelper helper) {
        try (Progress ignored = new Progress(helper)) {
            List<EntityType<?>> types = new ArrayList<>(List.of(EntityType.BAT, EntityType.SLIME,
                    EntityType.MAGMA_CUBE, EntityType.SILVERFISH));
            for (MobKind kind : MobKind.values()) {
                switch (kind.family()) {
                    case BAT, CUBE, SILVERFISH -> types.add(MiteMobs.type(kind));
                }
            }
            for (var type : types) {
                set(helper, 1L);
                Mob attacker = mob(helper, type);
                NeoForge.EVENT_BUS.post(new EntityJoinLevelEvent(attacker, helper.getLevel(), false));
                float maximum = attacker.getMaxHealth();
                attacker.setHealth(maximum / 2F);
                set(helper, 300L);
                MonsterDayScaling.refresh(attacker);
                health(helper, attacker, maximum, maximum / 2F);
                helper.assertFalse(MonsterDayScaling.handles(attacker), "No calendar melee scaling for " + type);
                helper.assertFalse(attacker.getPersistentData().contains(MonsterDayScaling.DATA_KEY), "No calendar snapshot for " + type);
                close(helper, MonsterDayScaling.attackMultiplier(attacker), 1D, "Neutral calendar multiplier for " + type);
                close(helper, MonsterDayScaling.attackBase(attacker, 3D), 3D, "Unchanged innate attack for " + type);
                if (type == EntityType.BAT) continue;
                Mob target = cow(helper);
                if (attacker instanceof Slime) {
                    hit(helper, target, target.damageSources().mobAttack(attacker), 4F, 4F);
                } else {
                    double attack = attacker.getAttributeValue(Attributes.ATTACK_DAMAGE);
                    helper.assertTrue(attacker.doHurtTarget(target), "Melee lands for " + type);
                    close(helper, target.getMaxHealth() - target.getHealth(), attack, "Actual melee damage for " + type);
                }
                hit(helper, target, target.damageSources().explosion(attacker, attacker), 6F, 6F);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void exemptFamiliesLoseSavedCalendarGrowthButKeepWoundsAndOtherModifiers(GameTestHelper helper) {
        try (Progress ignored = new Progress(helper)) {
            set(helper, 300L);
            for (MobKind kind : List.of(MobKind.VAMPIRE_BAT, MobKind.PUDDING, MobKind.NETHERSPAWN)) {
                Mob original = mob(helper, MiteMobs.type(kind));
                var attribute = original.getAttribute(Attributes.MAX_HEALTH);
                attribute.addPermanentModifier(new AttributeModifier(LEADER, 2D, AttributeModifier.Operation.ADD_VALUE));
                float maximum = original.getMaxHealth();
                attribute.addPermanentModifier(new AttributeModifier(HEALTH, 3D, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                original.setHealth(original.getMaxHealth() / 2F);
                original.getPersistentData().put(MonsterDayScaling.DATA_KEY, new CompoundTag());
                Mob restored = mob(helper, original.getType());
                restored.load(original.saveWithoutId(new CompoundTag()));
                MonsterDayScaling.join(new EntityJoinLevelEvent(restored, helper.getLevel(), true));
                MonsterDayScaling.refresh(restored);
                health(helper, restored, maximum, maximum / 2F);
                helper.assertFalse(restored.getAttribute(Attributes.MAX_HEALTH).hasModifier(HEALTH), "Stale growth removed for " + kind);
                helper.assertTrue(restored.getAttribute(Attributes.MAX_HEALTH).hasModifier(LEADER), "Other health bonus retained for " + kind);
                helper.assertFalse(restored.getPersistentData().contains(MonsterDayScaling.DATA_KEY), "Stale date removed for " + kind);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void animalsNativeBatsAndPlayersKeepTheirAttributes(GameTestHelper helper) {
        try (Progress ignored = new Progress(helper)) {
            set(helper, 65L);
            for (EntityType<?> type : List.of(EntityType.COW, EntityType.WOLF, EntityType.BAT, MiteMobs.type(MobKind.DIRE_WOLF))) {
                Mob animal = mob(helper, type); float maximum = animal.getMaxHealth(); animal.setHealth(maximum / 2F);
                helper.assertTrue(!MonsterDayScaling.handles(animal), "Friendly/animal-category identities remain outside hostile growth: " + type);
                MonsterDayScaling.refresh(animal); health(helper, animal, maximum, maximum / 2F);
                helper.assertTrue(!animal.getPersistentData().contains(MonsterDayScaling.DATA_KEY), "Excluded animals receive no growth metadata");
            }
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            float maximum = player.getMaxHealth(); player.setHealth(maximum / 2F);
            MonsterDayScaling.join(new EntityJoinLevelEvent(player, helper.getLevel(), false));
            close(helper, player.getMaxHealth(), maximum, "Players do not acquire monster maximum health");
            close(helper, player.getHealth(), maximum / 2F, "Player health is untouched by the monster join hook");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void attributedMeleeArrowsAndExplosionsScaleActualHealthLossExactlyOnce(GameTestHelper helper) {
        try (Progress ignored = new Progress(helper)) {
            set(helper, 1L);
            Mob attacker = mob(helper, EntityType.ZOMBIE), target = cow(helper);
            Arrow arrow = EntityType.ARROW.create(helper.getLevel());
            helper.assertTrue(arrow != null, "Native arrow source exists"); arrow.setOwner(attacker);
            hit(helper, target, target.damageSources().arrow(arrow, attacker), 20F, 20F);
            hit(helper, target, target.damageSources().arrow(arrow, attacker), 6F, 6F);
            set(helper, 2L);
            hit(helper, target, target.damageSources().arrow(arrow, attacker), 20F, 20.1F);
            hit(helper, target, target.damageSources().arrow(arrow, attacker), 6F, 6.1F);
            set(helper, 65L);
            for (DamageSource source : List.of(target.damageSources().mobAttack(attacker), target.damageSources().arrow(arrow, attacker),
                    target.damageSources().explosion(attacker, attacker))) {
                hit(helper, target, source, 20F, 26.912F);
                hit(helper, target, source, 6F, 12.4F);
            }
            set(helper, 97L);
            hit(helper, target, target.damageSources().arrow(arrow, attacker), 20F, 31.21792F);
            helper.assertTrue(!attacker.getAttribute(Attributes.ATTACK_DAMAGE).hasModifier(HEALTH), "No health multiplier is installed on attack damage");
            arrow.discard(); target.discard(); attacker.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void witchPotionsAndMonsterBreathKeepTheirPotencyAtEveryDate(GameTestHelper helper) {
        try (Progress ignored = new Progress(helper)) {
            Mob witch = mob(helper, EntityType.WITCH), zombie = mob(helper, EntityType.ZOMBIE), target = cow(helper);
            var potion = EntityType.POTION.create(helper.getLevel());
            var cloud = EntityType.AREA_EFFECT_CLOUD.create(helper.getLevel());
            potion.setOwner(witch);
            cloud.setOwner(zombie);
            var types = helper.getLevel().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE);
            for (long day : new long[]{1, 65, 161}) {
                set(helper, day);
                hit(helper, target, target.damageSources().indirectMagic(potion, witch), 6F, 6F);
                hit(helper, target, target.damageSources().indirectMagic(cloud, zombie), 6F, 6F);
                hit(helper, target, new DamageSource(types.getHolderOrThrow(DamageTypes.MAGIC), witch), 6F, 6F);
                hit(helper, target, new DamageSource(types.getHolderOrThrow(DamageTypes.DRAGON_BREATH), cloud, zombie), 6F, 6F);
            }
            potion.discard(); cloud.discard(); target.discard(); witch.discard(); zombie.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void incomingGrowthRunsBeforeNativeNpcArmor(GameTestHelper helper) throws ReflectiveOperationException {
        try (Progress ignored = new Progress(helper)) {
            set(helper, 65L);
            Mob attacker = mob(helper, EntityType.ZOMBIE), target = cow(helper);
            target.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            target.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            target.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
            target.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
            equipment(target);
            close(helper, target.getAttributeValue(Attributes.ARMOR), 18D, "The real NPC wears balanced iron armor");
            close(helper, target.getAttributeValue(Attributes.ARMOR_TOUGHNESS), 2D, "The real NPC gains one half toughness from each iron piece");
            // Day 65 grows raw 20 to 26.912 before armor 18 and toughness 2 reduce it.
            hit(helper, target, target.damageSources().mobAttack(attacker), 20F, 19.123451904F);
            for (EquipmentSlot slot : ARMOR) helper.assertValueEqual(target.getItemBySlot(slot).getDamageValue(), 0,
                    "Calendar growth does not change the established NPC equipment wear policy");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void environmentUnownedProjectilesPlayerAndAnimalSourcesNeverGainMonsterDamage(GameTestHelper helper) {
        try (Progress ignored = new Progress(helper)) {
            set(helper, 65L);
            Mob target = cow(helper), animal = mob(helper, EntityType.WOLF);
            Mob hostile = mob(helper, EntityType.ZOMBIE);
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            Arrow arrow = EntityType.ARROW.create(helper.getLevel());
            helper.assertTrue(arrow != null, "Native unowned arrow source exists");
            for (DamageSource source : List.of(target.damageSources().generic(), target.damageSources().fall(),
                    target.damageSources().arrow(arrow, null), target.damageSources().explosion(null, null),
                    target.damageSources().thorns(hostile), new DamageSource(helper.getLevel().registryAccess()
                            .registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(SourcePlayerCombat.HAND_DAMAGE), hostile),
                    target.damageSources().mobAttack(animal), target.damageSources().playerAttack(player), target.damageSources().arrow(arrow, player)))
                hit(helper, target, source, 20F, 20F);
            arrow.discard(); target.discard(); animal.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void existingAttackersFollowClockRollbackAndCanceledIncomingDamageRemainsCanceled(GameTestHelper helper) {
        try (Progress ignored = new Progress(helper)) {
            set(helper, 65L);
            Mob attacker = mob(helper, EntityType.ZOMBIE), target = cow(helper);
            hit(helper, target, target.damageSources().mobAttack(attacker), 20F, 26.912F);
            MonsterDayScaling.refresh(attacker); set(helper, 1L);
            hit(helper, target, target.damageSources().mobAttack(attacker), 20F, 20F);
            LivingIncomingDamageEvent canceled = new LivingIncomingDamageEvent(target,
                    new DamageContainer(target.damageSources().mobAttack(attacker), 20F));
            canceled.setCanceled(true); MonsterDayScaling.damage(canceled);
            close(helper, canceled.getAmount(), 20F, "An already canceled damage event is not altered");
            LivingIncomingDamageEvent huge = new LivingIncomingDamageEvent(target,
                    new DamageContainer(target.damageSources().mobAttack(attacker), Float.MAX_VALUE));
            MonsterDayScaling.damage(huge);
            helper.assertTrue(Float.isFinite(huge.getAmount()), "Scaled damage remains finite at the float storage limit");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void nativeArrowImpactUsesTheCurrentDayEvenWhenTheShooterWasAlreadyLoaded(GameTestHelper helper) throws ReflectiveOperationException {
        try (Progress ignored = new Progress(helper)) {
            set(helper, 1L);
            Mob shooter = mob(helper, EntityType.SKELETON), target = cow(helper);
            MonsterDayScaling.refresh(shooter);
            Method impact = AbstractArrow.class.getDeclaredMethod("onHitEntity", EntityHitResult.class);
            impact.setAccessible(true);
            long[] days = {1L, 2L, 65L, 1L};
            double[] expected = {2D, 2.1D, 8.4D, 2D};
            for (int index = 0; index < days.length; index++) {
                set(helper, days[index]);
                Arrow arrow = new Arrow(helper.getLevel(), shooter, new ItemStack(Items.ARROW), null);
                arrow.setDeltaMovement(1D, 0D, 0D);
                target.setHealth(target.getMaxHealth());
                target.invulnerableTime = 0;
                impact.invoke(arrow, new EntityHitResult(target));
                close(helper, target.getMaxHealth() - target.getHealth(), expected[index],
                        "A real two-damage arrow gains one tenth per day until twenty and follows clock rollback");
                arrow.discard();
            }
            set(helper, 65L);
            Arrow projectile = new Arrow(helper.getLevel(), shooter, new ItemStack(Items.ARROW), null);
            var type = helper.getLevel().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.ARROW);
            hit(helper, target, new DamageSource(type, projectile, null), 20F, 26.912F);
            hit(helper, target, new DamageSource(type, projectile, null), 6F, 12.4F);
            projectile.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void actualZombieBareAttackGrowsBeforeWeaponDamageIsAdded(GameTestHelper helper) throws ReflectiveOperationException {
        try (Progress ignored = new Progress(helper)) {
            set(helper, 65L);
            Zombie attacker = (Zombie)mob(helper, EntityType.ZOMBIE);
            attacker.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(6D);
            Mob target = cow(helper);
            float[] raw = {Float.NaN}, incoming = {Float.NaN}; int[] calls = {0};
            Consumer<LivingIncomingDamageEvent> capture = event -> {
                if (event.getEntity() == target && event.getSource().getEntity() == attacker) {
                    raw[0] = event.getOriginalAmount(); incoming[0] = event.getAmount(); calls[0]++;
                }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, LivingIncomingDamageEvent.class, capture);
            try {
                double bareDamage = 0D, bareStrike = 0D;
                for (boolean armed : new boolean[]{false, true}) {
                    attacker.setItemSlot(EquipmentSlot.MAINHAND, armed ? new ItemStack(Items.IRON_SWORD) : ItemStack.EMPTY);
                    equipment(attacker);
                    double combined = attacker.getAttributeValue(Attributes.ATTACK_DAMAGE);
                    if (!armed) bareDamage = combined;
                    else helper.assertTrue(combined > bareDamage, "Native iron-sword attributes add to the zombie's own attack strength");
                    MonsterDayScaling.refresh(attacker);
                    close(helper, attacker.getAttributeValue(Attributes.ATTACK_DAMAGE), combined,
                            "Refreshing calendar growth does not pre-multiply base or equipped attack attributes");
                    target.setHealth(200F); target.invulnerableTime = 0; calls[0] = 0;
                    helper.assertTrue(attacker.doHurtTarget(target), "Actual zombie melee with the current held stack succeeds");
                    helper.assertValueEqual(calls[0], 1, "A native melee strike enters the common incoming-damage pipeline once");
                    double weaponDelta = combined - bareDamage;
                    double expected = 12.4D + weaponDelta;
                    close(helper, raw[0], expected, "The twenty reference adds 6.4 before the weapon bonus across two settlements");
                    close(helper, incoming[0], expected, "A real melee transaction is not multiplied again at the common incoming boundary");
                    close(helper, 200F - target.getHealth(), expected, "Native melee health loss includes grown innate attack plus weapon damage");
                    close(helper, MonsterDayScaling.attackMultiplier(attacker), 1.3456D, "Day 65 uses two compounded 16-percent increments");
                    if (!armed) bareStrike = raw[0];
                    else close(helper, raw[0] - bareStrike, weaponDelta, "Equipping a sword adds exactly its original attack modifier, without date multiplication");
                }
                attacker.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(-1D);
                double weaponAdjusted = attacker.getAttributeValue(Attributes.ATTACK_DAMAGE);
                target.invulnerableTime = 0;
                helper.assertTrue(attacker.doHurtTarget(target), "A sword can offset a negative command-supplied attack base");
                close(helper, incoming[0], weaponAdjusted, "Native combat still combines the negative base with the weapon");
            } finally { NeoForge.EVENT_BUS.unregister(capture); }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void lowInnateAttackUsesTheAttainedValueAfterCrossingTwentyAndRewinds(GameTestHelper helper) {
        try (Progress ignored = new Progress(helper)) {
            Zombie attacker = (Zombie)mob(helper, EntityType.ZOMBIE);
            Mob target = cow(helper);
            var attack = attacker.getAttribute(Attributes.ATTACK_DAMAGE);
            attack.setBaseValue(19.95D);
            long[] days = {1L, 2L, 3L, 1L};
            double[] expected = {19.95D, 20.05D, 20.15025D, 19.95D};
            for (int index = 0; index < days.length; index++) {
                set(helper, days[index]);
                target.setHealth(target.getMaxHealth());
                target.invulnerableTime = 0;
                helper.assertTrue(attacker.doHurtTarget(target), "The same native attacker can strike on day " + days[index]);
                close(helper, target.getMaxHealth() - target.getHealth(), expected[index],
                        "Innate damage follows the threshold transition and calendar rewind on day " + days[index]);
                close(helper, attack.getBaseValue(), 19.95D, "Calendar damage preserves the native attribute basis");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void bossHealthGrowsPastOneMillionWhileDamageStaysNative(GameTestHelper helper) {
        try (Progress ignored = new Progress(helper)) {
            set(helper, 3_000L);
            for (EntityType<?> type : List.of(EntityType.ENDER_DRAGON, EntityType.WITHER)) {
                Mob boss = mob(helper, type);
                float maximum = boss.getMaxHealth(); boss.setHealth(maximum / 2F);
                for (int refresh = 0; refresh < 3; refresh++) MonsterDayScaling.refresh(boss);
                float grown = boss.getMaxHealth();
                helper.assertTrue(grown > 1_000_000F, "Boss health grows beyond the previous ITE limit: " + type);
                health(helper, boss, grown, grown / 2F);
                set(helper, 3_001L);
                MonsterDayScaling.refresh(boss);
                helper.assertTrue(boss.getMaxHealth() > grown, "Boss health still grows the next day: " + type);
                set(helper, 3_000L);
                close(helper, MonsterDayScaling.attackBase(boss, 7.5D), 7.5D, "Boss innate melee damage retains its native base");
                close(helper, MonsterDayScaling.attackMultiplier(boss), 1D, "Boss attributed damage retains a neutral multiplier");
                try (MonsterMeleeScaling.Scope scope = MonsterMeleeScaling.enter(boss)) {
                    close(helper, MonsterMeleeScaling.attackValue(boss, 9D), 9D, "The native melee scope cannot grow an excluded boss");
                }
            }
            Mob ordinary = mob(helper, EntityType.ZOMBIE);
            MonsterDayScaling.refresh(ordinary);
            helper.assertTrue(ordinary.getMaxHealth() > 20F && MonsterDayScaling.attackMultiplier(ordinary) > 1D,
                    "The same far-future date grows ordinary monster health and attack");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void bossOwnedMeleeProjectilesExplosionsAndSpellsKeepIncomingDamage(GameTestHelper helper) {
        try (Progress ignored = new Progress(helper)) {
            set(helper, 100_001L);
            Mob target = cow(helper);
            for (EntityType<?> type : List.of(EntityType.ENDER_DRAGON, EntityType.WITHER)) {
                Mob boss = mob(helper, type);
                Arrow arrow = EntityType.ARROW.create(helper.getLevel());
                helper.assertTrue(arrow != null, "A native projectile can carry the boss owner"); arrow.setOwner(boss);
                try {
                    for (DamageSource source : List.of(target.damageSources().mobAttack(boss), target.damageSources().arrow(arrow, boss),
                            target.damageSources().explosion(boss, boss), target.damageSources().indirectMagic(arrow, boss))) {
                        for (float raw : new float[]{7.5F, 20F}) {
                            LivingIncomingDamageEvent event = new LivingIncomingDamageEvent(target, new DamageContainer(source, raw));
                            MonsterDayScaling.damage(event);
                            close(helper, event.getAmount(), raw, "Boss-owned damage retains its native value: " + source);
                        }
                    }
                } finally { arrow.discard(); boss.discard(); }
            }
            target.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void legacyCappedMonstersRecalculateOnJoinAndTickWhilePreservingWoundsAndOtherData(GameTestHelper helper) {
        try (Progress ignored = new Progress(helper)) {
            set(helper, 3_000L);
            for (EntityType<?> type : List.of(EntityType.ENDER_DRAGON, EntityType.WITHER, EntityType.WARDEN)) {
                for (boolean join : new boolean[]{true, false}) {
                    Mob original = mob(helper, type);
                    float nativeMaximum = original.getMaxHealth();
                    var attribute = original.getAttribute(Attributes.MAX_HEALTH);
                    attribute.addPermanentModifier(new AttributeModifier(LEADER, .5D, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                    attribute.addPermanentModifier(new AttributeModifier(HEALTH, 1024D / (nativeMaximum * 1.5D) - 1D,
                            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                    original.setHealth(original.getMaxHealth() / 4F);
                    CompoundTag progress = new CompoundTag(); progress.putInt("version", 1); progress.putLong("day", 65L);
                    original.getPersistentData().put(MonsterDayScaling.DATA_KEY, progress);
                    original.getPersistentData().putInt("mite_test:boss_marker", 42);
                    CompoundTag saved = new CompoundTag(); original.saveWithoutId(saved);
                    saved.putString("id", BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
                    Mob restored = (Mob)EntityType.loadEntityRecursive(saved, helper.getLevel(), Function.identity());
                    helper.assertTrue(restored != null, "The legacy boss reconstructs through native entity loading");
                    helper.assertTrue(restored.getAttribute(Attributes.MAX_HEALTH).hasModifier(HEALTH),
                            "The fixture really loads an old permanent calendar modifier");
                    health(helper, restored, 1024F, 256F);
                    if (join) MonsterDayScaling.join(new EntityJoinLevelEvent(restored, helper.getLevel(), true));
                    else for (int tick = 1; tick <= 20; tick++) {
                        restored.tickCount = tick;
                        MonsterDayScaling.tick(new EntityTickEvent.Post(restored));
                    }
                    float expected = (float) MonsterGrowthRules.health(3_000L, nativeMaximum * 1.5D, false,
                            MonsterGrowthRules.DEFAULTS, 1D);
                    health(helper, restored, expected, expected / 4F);
                    helper.assertTrue(restored.getAttribute(Attributes.MAX_HEALTH).hasModifier(LEADER),
                            "An independent permanent boss health modifier survives migration");
                    helper.assertValueEqual(restored.getAttribute(Attributes.MAX_HEALTH).getModifiers().size(), 2,
                            "The legacy date modifier is replaced once");
                    helper.assertValueEqual(restored.getPersistentData().getCompound(MonsterDayScaling.DATA_KEY).getLong("day"),
                            3_000L, "The saved growth date catches up");
                    helper.assertValueEqual(restored.getPersistentData().getInt("mite_test:boss_marker"), 42,
                            "Unrelated persistent boss data survives migration");
                    MonsterDayScaling.refresh(restored);
                    health(helper, restored, expected, expected / 4F);
                    CompoundTag cleaned = new CompoundTag(); restored.saveWithoutId(cleaned);
                    cleaned.putString("id", BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
                    Mob reloaded = (Mob)EntityType.loadEntityRecursive(cleaned, helper.getLevel(), Function.identity());
                    helper.assertTrue(reloaded != null, "The cleaned boss saves and loads natively");
                    MonsterDayScaling.join(new EntityJoinLevelEvent(reloaded, helper.getLevel(), true));
                    health(helper, reloaded, expected, expected / 4F);
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void taggedLordsGainCalendarHealthAndDamageOnLoadingAnOldSave(GameTestHelper helper) throws ReflectiveOperationException {
        try (Progress ignored = new Progress(helper)) {
            checkTaggedLordGrowth(helper, MiteMobs.type(MobKind.BONE_LORD));
            if (ModList.get().isLoaded("modern_ite"))
                checkTaggedLordGrowth(helper, BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse("modern_ite:zombie_lord")).orElseThrow());
        }
        helper.succeed();
    }

    private static void checkTaggedLordGrowth(GameTestHelper helper, EntityType<?> type) throws ReflectiveOperationException {
        var holder = type.builtInRegistryHolder();
        var originalTags = holder.tags().toList();
        var bossTags = new ArrayList<>(originalTags);
        if (!bossTags.contains(Tags.EntityTypes.BOSSES)) bossTags.add(Tags.EntityTypes.BOSSES);
        Method bind = holder.getClass().getDeclaredMethod("bindTags", Collection.class);
        bind.setAccessible(true);
        try {
            bind.invoke(holder, bossTags);
            helper.assertTrue(type.is(Tags.EntityTypes.BOSSES), "The lord is tagged as a boss: " + type);
            set(helper, 1L);
            Mob original = mob(helper, type);
            float nativeMaximum = original.getMaxHealth();
            original.setHealth(nativeMaximum / 2F);
            CompoundTag saved = new CompoundTag();
            original.saveWithoutId(saved);
            saved.putString("id", BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
            set(helper, 65L);
            // ITE updates the zombie lord's species health before applying shared calendar growth.
            float currentBase = mob(helper, type).getMaxHealth();
            Mob lord = (Mob)EntityType.loadEntityRecursive(saved, helper.getLevel(), Function.identity());
            helper.assertTrue(lord != null && MonsterDayScaling.handles(lord), "The wounded lord loads as a growth participant: " + type);
            for (int repeat = 0; repeat < 2; repeat++) MonsterDayScaling.join(new EntityJoinLevelEvent(lord, helper.getLevel(), true));
            float grownMaximum = (float)MonsterGrowthRules.health(65L, currentBase, false, MonsterGrowthRules.DEFAULTS, 1D);
            health(helper, lord, grownMaximum, grownMaximum / 2F);
            helper.assertValueEqual(lord.getPersistentData().getCompound(MonsterDayScaling.DATA_KEY).getLong("day"), 65L,
                    "The lord adopts the world's current day: " + type);
            double nativeAttack = lord.getAttributeBaseValue(Attributes.ATTACK_DAMAGE);
            helper.assertTrue(nativeAttack > 0D && nativeAttack + 6.4D < 20D,
                    "The lord's innate attack stays below twenty throughout this fixture: " + type);
            Mob target = cow(helper);
            helper.assertTrue(lord.doHurtTarget(target), "The lord completes a native melee strike: " + type);
            close(helper, target.getMaxHealth() - target.getHealth(), nativeAttack + 6.4D, "Day 65 lord melee health loss: " + type);
            hit(helper, target, target.damageSources().explosion(lord, lord), 20F, 26.912F);
        } finally {
            bind.invoke(holder, originalTags);
        }
    }

    @GameTest(template = "empty")
    public static void nativeSixHealthSkeletonKeepsItsInitialSixAndUsesResetPeriodIncrementsWithoutCompoundingOnReload(GameTestHelper helper) {
        try (Progress ignored = new Progress(helper)) {
            set(helper, 1L);
            Mob skeleton = mob(helper, EntityType.SKELETON);
            health(helper, skeleton, 6F, 6F);
            MonsterDayScaling.refresh(skeleton); health(helper, skeleton, 6F, 6F);
            helper.assertTrue(!skeleton.getAttribute(Attributes.MAX_HEALTH).hasModifier(HEALTH),
                    "Initial six-health skeletons are not raised to twenty or assigned a nonneutral date modifier");
            skeleton.setHealth(3F);
            set(helper, 33L);
            MonsterDayScaling.refresh(skeleton); health(helper, skeleton, 12.4F, 6.2F); modifier(helper, skeleton, 6.4D / 6D);
            set(helper, 65L);
            MonsterDayScaling.refresh(skeleton); health(helper, skeleton, 18.8F, 9.4F); modifier(helper, skeleton, 12.8D / 6D);
            for (int repeat = 0; repeat < 20; repeat++) MonsterDayScaling.refresh(skeleton);
            health(helper, skeleton, 18.8F, 9.4F);
            CompoundTag saved = new CompoundTag(); skeleton.saveWithoutId(saved);
            saved.putString("id", "minecraft:skeleton");
            set(helper, 1L);
            Mob restored = (Mob)EntityType.loadEntityRecursive(saved, helper.getLevel(), Function.identity());
            helper.assertTrue(restored != null, "A real native skeleton reloads with its date and ordinary max-health attributes");
            for (boolean loaded : new boolean[]{true, false, true}) {
                MonsterDayScaling.join(new EntityJoinLevelEvent(restored, helper.getLevel(), loaded));
                health(helper, restored, 6F, 3F);
                helper.assertTrue(!restored.getAttribute(Attributes.MAX_HEALTH).hasModifier(HEALTH),
                        "The restored skeleton removes its saved growth when the date goes back to day one");
            }
            set(helper, 65L);
            MonsterDayScaling.refresh(restored);
            health(helper, restored, 18.8F, 9.4F); modifier(helper, restored, 12.8D / 6D);
            close(helper, restored.getAttributeBaseValue(Attributes.MAX_HEALTH), 6D,
                    "The detached growth calculation preserves the original six-health base across save and read");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void skeletonsAndOtherMonstersShareFortyReferenceUntilTheyReachIt(GameTestHelper helper) {
        try (Progress ignored = new Progress(helper)) {
            for (double basis : new double[]{20D, 30D}) {
                set(helper, 1L);
                Mob skeleton = mob(helper, EntityType.SKELETON);
                skeleton.getAttribute(Attributes.MAX_HEALTH).setBaseValue(basis); skeleton.setHealth((float)basis);
                MonsterDayScaling.refresh(skeleton); health(helper, skeleton, (float)basis, (float)basis);
                set(helper, 33L);
                MonsterDayScaling.refresh(skeleton); health(helper, skeleton, (float)basis + 6.4F, (float)basis + 6.4F);
                set(helper, 65L);
                MonsterDayScaling.refresh(skeleton); health(helper, skeleton, (float)basis + 12.8F, (float)basis + 12.8F);
                close(helper, skeleton.getAttributeBaseValue(Attributes.MAX_HEALTH), basis,
                        "The greater skeleton basis is not replaced by an unconditional twenty-health value");
            }
            set(helper, 1L);
            Mob smallZombie = mob(helper, EntityType.ZOMBIE);
            smallZombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(6D); smallZombie.setHealth(3F);
            MonsterDayScaling.refresh(smallZombie); health(helper, smallZombie, 6F, 3F);
            set(helper, 33L);
            MonsterDayScaling.refresh(smallZombie); health(helper, smallZombie, 12.4F, 6.2F);
            set(helper, 65L);
            MonsterDayScaling.refresh(smallZombie); health(helper, smallZombie, 18.8F, 9.4F);
            modifier(helper, smallZombie, 12.8D / 6D);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aSkeletonsOtherNativeModifiersAreIncludedInItsBasisButThePreviousDateModifierIsExcluded(GameTestHelper helper) {
        try (Progress ignored = new Progress(helper)) {
            set(helper, 1L);
            Mob skeleton = mob(helper, EntityType.SKELETON);
            skeleton.getAttribute(Attributes.MAX_HEALTH).addPermanentModifier(new AttributeModifier(LEADER, 4D,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            skeleton.setHealth(15F);
            health(helper, skeleton, 30F, 15F);
            set(helper, 33L);
            MonsterDayScaling.refresh(skeleton); health(helper, skeleton, 36.4F, 18.2F); modifier(helper, skeleton, 6.4D / 30D);
            for (int repeat = 0; repeat < 20; repeat++) MonsterDayScaling.refresh(skeleton);
            health(helper, skeleton, 36.4F, 18.2F);
            set(helper, 65L);
            MonsterDayScaling.refresh(skeleton); health(helper, skeleton, 42.8F, 21.4F); modifier(helper, skeleton, 12.8D / 30D);
            helper.assertValueEqual(skeleton.getAttribute(Attributes.MAX_HEALTH).getModifiers().size(), 2,
                    "The actual thirty-health basis retains one independent native modifier plus one date modifier");
            close(helper, skeleton.getAttribute(Attributes.MAX_HEALTH).getModifier(LEADER).amount(), 4D,
                    "Reading the detached health basis does not remove or alter native leader modifiers");
        }
        helper.succeed();
    }

    private static final class Progress implements AutoCloseable {
        private final ServerLevel level;
        private final long time, highest;
        private Progress(GameTestHelper helper) {
            level = helper.getLevel().getServer().overworld(); time = level.getDayTime();
            highest = BloodMoonInvasionData.get(level).highestDay();
        }
        @Override public void close() {
            level.setDayTime(time); BloodMoonInvasionData.get(level).restoreProgress(highest);
        }
    }
}
