package io.github.ningmeng123.mite.entity;

import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.api.MiteExtensions;
import io.github.ningmeng123.mite.worldgen.DungeonsAriseStructures;
import io.github.ningmeng123.mite.worldgen.MiteWorldDimensions;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;

/** Persistent spawn bonuses compose with calendar growth and survive dimension travel. @author NingMeng123 */
@EventBusSubscriber(modid = Mite.MOD_ID)
public final class MonsterBirthScaling {
    private static final String BIRTH_BONUS = "mite:hostile_dimension_birth";
    private static final double MULTIPLIER = 1.5D;
    private static final String DUNGEON_SPAWN = "mite:dungeons_arise_spawner";
    private static final double DUNGEON_MULTIPLIER = 1.5D;
    private static final AttributeModifier DUNGEON_ARMOR = new AttributeModifier(ResourceLocation.parse(DUNGEON_SPAWN),
            DUNGEON_MULTIPLIER - 1D, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    private static final ResourceLocation LEGACY_MODIFIER = ResourceLocation.parse(BIRTH_BONUS);
    private static final List<Holder<Attribute>> LEGACY_ATTRIBUTES = List.of(
            Attributes.MOVEMENT_SPEED, Attributes.FOLLOW_RANGE, Attributes.ARMOR, Attributes.ARMOR_TOUGHNESS,
            Attributes.KNOCKBACK_RESISTANCE, Attributes.ATTACK_SPEED, Attributes.ATTACK_KNOCKBACK);

    private MonsterBirthScaling() {}

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void spawner(FinalizeSpawnEvent event) {
        if (!MobSpawnType.isSpawner(event.getSpawnType()) || event.isSpawnCancelled() || event.getSpawner() == null) return;
        var owner = event.getSpawner().left().orElse(null);
        if (!(owner instanceof SpawnerBlockEntity || owner instanceof TrialSpawnerBlockEntity)
                || !DungeonsAriseStructures.owns(owner)) return;
        // NeoForge also fires for custom SpawnData that skips vanilla finalizeSpawn.
        event.getEntity().getSelfAndPassengers().forEach(entity -> {
            if (entity instanceof Mob mob && MonsterDayScaling.supportsDamageScaling(mob))
                mob.getPersistentData().putBoolean(DUNGEON_SPAWN, true);
        });
    }

    static void join(Mob mob, ServerLevel level, boolean loadedFromDisk) {
        if (!MonsterDayScaling.supportsDamageScaling(mob)) return;
        var data = mob.getPersistentData();
        if (data.getBoolean(DUNGEON_SPAWN)) {
            var armor = mob.getAttribute(Attributes.ARMOR);
            if (armor != null) armor.addOrUpdateTransientModifier(DUNGEON_ARMOR);
        }
        if (!data.contains(BIRTH_BONUS)) {
            // Record neutral origins as well so later dimension joins do not change this decision.
            var dimension = level.dimension();
            data.putBoolean(BIRTH_BONUS, !loadedFromDisk && (dimension.equals(Level.NETHER)
                    || dimension.equals(MiteWorldDimensions.UNDERWORLD)));
            return;
        }
        // MonsterDayScaling uses the saved flag even after travel. Strip only the old permanent extras.
        if (!data.getBoolean(BIRTH_BONUS)) return;
        for (var key : LEGACY_ATTRIBUTES) {
            if (mob.getAttributes().hasModifier(key, LEGACY_MODIFIER)) {
                mob.getAttribute(key).removeModifier(LEGACY_MODIFIER);
            }
        }
    }

    static double multiplier(Mob mob) {
        double dimension = mob.getPersistentData().getBoolean(BIRTH_BONUS) ? MULTIPLIER : 1D;
        return dimension * dungeonMultiplier(mob);
    }

    static double dungeonMultiplier(Mob mob) {
        return mob.getPersistentData().getBoolean(DUNGEON_SPAWN) ? DUNGEON_MULTIPLIER : 1D;
    }

    public static double damageMultiplier(Mob mob) {
        return MiteExtensions.policy().scalesMonsterDamage(mob) ? multiplier(mob) : 1D;
    }
}
