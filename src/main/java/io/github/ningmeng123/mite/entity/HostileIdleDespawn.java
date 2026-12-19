package io.github.ningmeng123.mite.entity;

import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.mixin.SourceMobDropChanceAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.horse.SkeletonHorse;
import net.minecraft.world.entity.animal.horse.ZombieHorse;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** The persisted deadline uses game time, including time spent in unloaded chunks. @author NingMeng123 */
@EventBusSubscriber(modid = Mite.MOD_ID)
public final class HostileIdleDespawn {
    private static final String DEADLINE = "mite_hostile_idle_deadline";
    private static final String PICKED_UP_ITEM = "mite_hostile_picked_up_item";
    private static final int GRACE = 5 * 60 * 20;
    private static final TagKey<EntityType<?>> EXEMPT = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(Mite.MOD_ID, "idle_despawn_exempt"));
    private HostileIdleDespawn() {}

    /** Keep the pickup history even if the item is eaten, broken or taken away. */
    public static void pickedUpItem(Mob mob) {
        if (!(mob.level() instanceof ServerLevel) || !HostileAiRange.hostile(mob)) return;
        mob.setPersistenceRequired();
        mob.getPersistentData().putBoolean(PICKED_UP_ITEM, true);
    }

    /** An accepted target can change twice between entity ticks, e.g. after a hit and a logout. */
    public static void changedTarget(Mob mob, Entity previous, Entity current) {
        if (previous == current || !(mob.level() instanceof ServerLevel level) || !HostileAiRange.hostile(mob)) return;
        if (HostileAiRange.playerOf(mob, current) != null) mob.getPersistentData().remove(DEADLINE);
        else if (HostileAiRange.playerOf(mob, previous) != null)
            mob.getPersistentData().putLong(DEADLINE, level.getGameTime() + GRACE);
    }

    @SubscribeEvent public static void join(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof Mob mob)
                || !HostileAiRange.hostile(mob)) return;
        var data = mob.getPersistentData();
        if (event.loadedFromDisk() && !data.getBoolean(PICKED_UP_ITEM) && hasLegacyPickup(mob))
            data.putBoolean(PICKED_UP_ITEM, true);
        if (!data.contains(DEADLINE)) data.putLong(DEADLINE, level.getGameTime() + GRACE);
    }

    // Older saves have no pickup history. Vanilla marks collected gear as persistent and guaranteed to drop.
    private static boolean hasLegacyPickup(Mob mob) {
        if (!mob.isPersistenceRequired()) return false;
        var chances = (SourceMobDropChanceAccess)mob;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (!mob.getItemBySlot(slot).isEmpty() && chances.mite$equipmentDropChance(slot) > 1F) return true;
        }
        return false;
    }

    @SubscribeEvent public static void tick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel level)
                || !mob.isAlive() || !HostileAiRange.hostile(mob)) return;
        var data = mob.getPersistentData();
        if (HostileAiRange.pursuedPlayer(mob) != null
                || mob.getVehicle() instanceof Mob mount && HostileAiRange.pursuedPlayer(mount) != null) {
            if (data.contains(DEADLINE)) data.remove(DEADLINE);
            return;
        }
        long deadline = data.getLong(DEADLINE);
        if (deadline == 0) {
            data.putLong(DEADLINE, level.getGameTime() + GRACE);
            return;
        }
        if (level.getGameTime() < deadline || protectedMob(mob)) return;
        // An occupied mount follows its rider's lifetime. Never abandon a named rider or eject a player.
        for (Entity passenger : mob.getPassengers()) {
            if (passenger instanceof Player || passenger instanceof Mob rider && HostileAiRange.hostile(rider)) return;
        }
        Mob part = mob;
        while (true) {
            Entity vehicle = part.getVehicle();
            boolean removeMount = vehicle instanceof Mob carrier && carrier.getPassengers().size() == 1
                    && !protectedMob(carrier) && HostileAiRange.pursuedPlayer(carrier) == null;
            part.discard();
            if (!removeMount) return;
            part = (Mob)vehicle;
        }
    }

    private static boolean protectedMob(Mob mob) {
        if (mob.hasCustomName() || mob.getPersistentData().getBoolean(PICKED_UP_ITEM) || mob.getType().is(EXEMPT)
                || mob instanceof WitherBoss || mob instanceof EnderDragon || mob instanceof Warden) return true;
        if (mob instanceof TamableAnimal animal && animal.isTame()) return true;
        if (mob instanceof AbstractHorse horse && horse.isTamed()) {
            // Wild undead jockeys are born rideable. A player-owned, saddled or ordinary tame horse stays.
            return horse.getOwnerUUID() != null || horse.isSaddled()
                    || !(horse instanceof SkeletonHorse || horse instanceof ZombieHorse)
                    || !(horse.getFirstPassenger() instanceof Mob rider && HostileAiRange.hostile(rider));
        }
        return false;
    }
}
