package io.github.ningmeng123.mite.gametest;

import io.github.ningmeng123.mite.entity.HostileIdleDespawn;
import io.github.ningmeng123.mite.entity.R196NpcNeeds;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercise the actual name tag and pickup paths before expiring the idle timer. @author NingMeng123 */
@GameTestHolder("mite")
@PrefixGameTestTemplate(false)
public final class HostileIdleDespawnGameTests {
    @GameTest(template = "empty")
    public static void playerNamedZombieSurvivesIdleCleanupAfterReload(GameTestHelper h) {
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var zombie = EntityType.ZOMBIE.create(h.getLevel());
        ItemStack tag = new ItemStack(Items.NAME_TAG);
        tag.set(DataComponents.CUSTOM_NAME, Component.literal("Keeper"));
        player.setItemInHand(InteractionHand.MAIN_HAND, tag);
        tag.interactLivingEntity(player, zombie, InteractionHand.MAIN_HAND);
        h.assertTrue(tag.isEmpty() && zombie.hasCustomName(), "The player used a name tag");
        Zombie loaded = reload(zombie);
        expire(loaded);
        h.assertTrue(loaded.isAlive() && loaded.hasCustomName() && loaded.isPersistenceRequired(),
                "The name tag protects against idle and distance despawning after a reload");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void actualPickupSurvivesGearLossReloadAndRiderCleanup(GameTestHelper h) {
        var zombie = new PickupZombie(h.getLevel());
        var armor = new ItemEntity(h.getLevel(), 0, 0, 0, new ItemStack(Items.IRON_CHESTPLATE));
        zombie.collect(armor);
        h.assertTrue(armor.isRemoved() && zombie.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE),
                "A successful world pickup equips the chestplate");
        zombie.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        Zombie loaded = reload(zombie);
        expire(loaded);
        h.assertTrue(loaded.isAlive() && loaded.isPersistenceRequired(), "Pickup protection outlasts the item");
        var rider = EntityType.SKELETON.create(h.getLevel());
        h.assertTrue(rider.startRiding(loaded, true), "The skeleton mounted the protected zombie");
        expire(rider);
        h.assertTrue(rider.isRemoved() && loaded.isAlive(), "Cleanup removes only the unprotected rider");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void consumedFoodCountsAsPickup(GameTestHelper h) {
        var zombie = EntityType.ZOMBIE.create(h.getLevel());
        var meat = new ItemEntity(h.getLevel(), 0, 0, 0, new ItemStack(Items.BEEF));
        h.assertTrue(R196NpcNeeds.pickUp(zombie, meat) && meat.isRemoved(), "The zombie consumed the meat");
        Zombie loaded = reload(zombie);
        expire(loaded);
        h.assertTrue(loaded.isAlive() && loaded.isPersistenceRequired(), "The consumed item needs no equipment slot");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void legacyPickupRecognizedBeforeEquipmentBreaks(GameTestHelper h) {
        var zombie = EntityType.ZOMBIE.create(h.getLevel());
        // Reproduce the original saved flags without invoking the new world pickup callback.
        zombie.equipItemIfPossible(new ItemStack(Items.IRON_HELMET));
        Zombie loaded = reload(zombie);
        loaded.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        expire(loaded);
        h.assertTrue(loaded.isAlive(), "Loading old collected equipment restores pickup protection");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void rejectedItemAndNaturalEquipmentDoNotProtect(GameTestHelper h) {
        var zombie = new PickupZombie(h.getLevel());
        zombie.setCanPickUpLoot(true);
        zombie.setPersistenceRequired();
        zombie.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        var rejected = new ItemEntity(h.getLevel(), 0, 0, 0, new ItemStack(Items.DIRT));
        zombie.collect(rejected);
        h.assertTrue(rejected.isAlive(), "The zombie did not accept the dirt");
        Zombie loaded = reload(zombie);
        expire(loaded);
        h.assertTrue(loaded.isRemoved(), "Persistence, ordinary gear and pickup ability alone give no exemption");
        var drowned = EntityType.DROWNED.create(h.getLevel());
        drowned.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.NAUTILUS_SHELL));
        drowned.setGuaranteedDrop(EquipmentSlot.OFFHAND);
        HostileIdleDespawn.join(new EntityJoinLevelEvent(drowned, h.getLevel(), true));
        expire(drowned);
        h.assertTrue(drowned.isRemoved(), "A guaranteed natural drop alone gives no exemption");
        h.succeed();
    }

    private static Zombie reload(Zombie original) {
        Zombie loaded = EntityType.ZOMBIE.create(original.level());
        loaded.load(original.saveWithoutId(new CompoundTag()));
        HostileIdleDespawn.join(new EntityJoinLevelEvent(loaded, loaded.level(), true));
        return loaded;
    }

    private static void expire(Mob mob) {
        mob.getPersistentData().putLong("mite_hostile_idle_deadline", mob.level().getGameTime() - 6001L);
        HostileIdleDespawn.tick(new EntityTickEvent.Post(mob));
    }

    private static final class PickupZombie extends Zombie {
        PickupZombie(ServerLevel level) { super(EntityType.ZOMBIE, level); }
        void collect(ItemEntity item) { super.pickUpItem(item); }
    }
}
