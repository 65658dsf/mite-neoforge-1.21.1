package io.github.ningmeng123.mite.gametest;

import com.mojang.authlib.GameProfile;
import io.github.ningmeng123.mite.combat.SpearCombat;
import io.github.ningmeng123.mite.crafting.WorkbenchRules;
import io.github.ningmeng123.mite.enchantment.R196Enchantments;
import io.github.ningmeng123.mite.entity.CamelHusk;
import io.github.ningmeng123.mite.entity.Parched;
import io.github.ningmeng123.mite.item.SpearMaterial;
import io.github.ningmeng123.mite.registry.DesertArms;
import io.github.ningmeng123.mite.worldgen.R196MobSpawning;
import java.util.ArrayList;
import java.util.Collections;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Riding-party lifecycle, real recipes, and server-authoritative spear hits. @author NingMeng123 */
@GameTestHolder("mite_desert_arms")
@PrefixGameTestTemplate(false)
public final class DesertArmsGameTests {
    private DesertArmsGameTests() {}

    @GameTest(template = "empty")
    public static void horsePartiesUseCamelWeightAndCommitWithTheirRider(GameTestHelper h) {
        var level = h.getLevel();
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        var desert = biomes.getOrThrow(Biomes.DESERT).getMobSettings().getMobs(MobCategory.MONSTER).unwrap();
        var camel = desert.stream().filter(e -> e.type == DesertArms.CAMEL_HUSK.get()).findFirst().orElseThrow();
        long time = level.getDayTime();
        try {
            level.setDayTime(18000);
            for (boolean skeleton : new boolean[]{true, false}) {
                var type = skeleton ? DesertArms.SKELETON_HORSE_JOCKEY.get() : DesertArms.ZOMBIE_HORSE_JOCKEY.get();
                var riderType = skeleton ? EntityType.SKELETON : EntityType.ZOMBIE;
                for (var biome : biomes.holders().toList()) {
                    var monsters = biome.value().getMobSettings().getMobs(MobCategory.MONSTER).unwrap();
                    var entries = monsters.stream().filter(e -> e.type == type).toList();
                    boolean nativeHabitat = biome.is(net.minecraft.tags.BiomeTags.IS_OVERWORLD) && monsters.stream().anyMatch(e -> e.type == riderType);
                    h.assertTrue(entries.size() == (nativeHabitat ? 1 : 0), "Native rider habitat for " + type + " in " + biome.key());
                    for (var entry : entries)
                        h.assertTrue(entry.getWeight().asInt() == camel.getWeight().asInt() && entry.minCount == camel.minCount
                                && entry.maxCount == camel.maxCount, "Rider weight and group size match the camel");
                }
                var mount = type.create(level);
                var pos = h.absolutePos(new BlockPos(2, 2, skeleton ? 2 : 5));
                mount.moveTo(new BlockPos(pos.getX(), level.getMinBuildHeight() + 1, pos.getZ()).getCenter());
                h.assertTrue(mount.checkSpawnRules(level, MobSpawnType.NATURAL), "Hostile horses accept dark ground without grass");
                mount.moveTo(pos.getBottomCenter());
                var result = R196MobSpawning.finalizeNaturalMonster(level, mount, null, 2);
                h.assertTrue(result.monsters() == 2 && mount.isAddedToLevel() && mount.getType().is(EntityTypeTags.UNDEAD),
                        "One natural roll admits the undead mount and rider together");
                var rider = mount.getControllingPassenger();
                h.assertTrue(rider != null && rider.isAddedToLevel() && rider.getType() == riderType
                        && rider.getMainHandItem().is(skeleton ? Items.BOW : DesertArms.spear(SpearMaterial.IRON)), "Adult rider controls its horse with its own weapon");
                CompoundTag saved = new CompoundTag();
                mount.save(saved);
                var loaded = EntityType.loadEntityRecursive(saved, level, e -> e);
                h.assertTrue(loaded != null && loaded.getPassengers().size() == 1 && loaded.getFirstPassenger().getType() == riderType,
                        "Save and load preserves exactly one rider");
                var refused = type.create(level);
                refused.moveTo(mount.position());
                h.assertTrue(R196MobSpawning.finalizeNaturalMonster(level, refused, null, 1).monsters() == 0
                        && !refused.isAddedToLevel(), "An insufficient monster budget rejects the whole party");
                rider.discard();
                mount.discard();
            }
        } finally {
            level.setDayTime(time);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void desertPartySurvivesSaveAndReload(GameTestHelper h) {
        var level = h.getLevel();
        var camel = DesertArms.CAMEL_HUSK.get().spawn(level, h.absolutePos(new BlockPos(2, 2, 2)), MobSpawnType.SPAWN_EGG);
        h.assertTrue(camel != null && camel.getPassengers().size() == 2, "Spawn egg creates the full party");
        h.assertTrue(camel.getControllingPassenger() instanceof Husk husk && husk.getMainHandItem().is(DesertArms.spear(SpearMaterial.IRON)), "Front rider controls camel and holds an iron spear");
        h.assertTrue(camel.getPassengers().get(1) instanceof Parched archer && archer.getMainHandItem().is(Items.BOW)
                && !archer.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100)), "Rear archer carries bow and resists Weakness");
        h.assertTrue(camel.getType().is(EntityTypeTags.UNDEAD) && camel.getPassengers().get(1).getType().is(EntityTypeTags.UNDEAD), "Both species use undead tags");
        CompoundTag saved = new CompoundTag();
        camel.save(saved);
        var restored = (CamelHusk) EntityType.loadEntityRecursive(saved, level, entity -> entity);
        h.assertTrue(restored != null && restored.getPassengers().size() == 2 && restored.getFirstPassenger() instanceof Husk
                && restored.getPassengers().get(1) instanceof Parched, "NBT restores both seats exactly once");
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        var desert = biomes.getHolderOrThrow(Biomes.DESERT).value().getMobSettings().getMobs(MobCategory.MONSTER).unwrap();
        var plains = biomes.getHolderOrThrow(Biomes.PLAINS).value().getMobSettings().getMobs(MobCategory.MONSTER).unwrap();
        h.assertTrue(desert.stream().anyMatch(e -> e.type == camel.getType()) && plains.stream().noneMatch(e -> e.type == camel.getType()), "Desert-only natural spawn pool");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void allSpearRecipesResolveToTheirMaterial(GameTestHelper h) {
        var level = h.getLevel();
        for (var material : SpearMaterial.values()) {
            var spear = DesertArms.spear(material);
            var slots = new ArrayList<>(Collections.nCopies(9, ItemStack.EMPTY));
            if (material == SpearMaterial.VIBRANIUM) {
                slots.set(1, new ItemStack(material.repairItem.get()));
                slots.set(4, new ItemStack(DesertArms.spear(SpearMaterial.ADAMANTIUM)));
            } else {
                slots.set(2, new ItemStack(material == SpearMaterial.WOOD ? Items.OAK_PLANKS : material.repairItem.get()));
                slots.set(4, new ItemStack(Items.STICK));
                slots.set(6, new ItemStack(Items.STICK));
            }
            var grid = CraftingInput.of(3, 3, slots);
            var matched = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level);
            h.assertTrue(matched.isPresent() && matched.get().value().assemble(grid, level.registryAccess()).is(spear), "Survival recipe for " + material + " got " + matched.map(r -> r.id().toString()));
            h.assertTrue(WorkbenchRules.required(new ItemStack(spear)) == WorkbenchRules.materialCapacity(material.material), "Workbench tier for " + material);
        }
        h.assertTrue(level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).containsKey(ResourceLocation.parse("mite:lunge")), "Lunge enchantment loaded");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void chargeUsesRelativeSpeedAndBlockClipping(GameTestHelper h) {
        var level = h.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "SpearCharge"));
        Vec3 origin = h.absolutePos(new BlockPos(2, 3, 1)).getBottomCenter();
        player.moveTo(origin, 0, 0);
        var stack = new ItemStack(DesertArms.spear(SpearMaterial.IRON));
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.startUsingItem(InteractionHand.MAIN_HAND);
        Zombie victim = target(h, origin.add(0, 0, 3));
        var mount = EntityType.HORSE.create(level);
        mount.setPos(victim.position());
        victim.startRiding(mount, true);
        float health = victim.getHealth();
        SpearCombat.charge(player, stack, SpearMaterial.IRON, 12);
        h.assertTrue(victim.getHealth() == health && victim.isPassenger(), "Standing still causes no impact");
        player.setKnownMovement(new Vec3(0, 0, .9));
        var wall = BlockPos.containing(player.getEyePosition().add(0, 0, 1.5));
        level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        SpearCombat.charge(player, stack, SpearMaterial.IRON, 13);
        h.assertTrue(victim.getHealth() == health && victim.isPassenger(), "Wall stops a charge");
        level.removeBlock(wall, false);
        SpearCombat.charge(player, stack, SpearMaterial.IRON, 14);
        h.assertTrue(victim.getHealth() < health && !victim.isPassenger(), "Fast open charge deals damage and unseats rider");
        var fresh = target(h, origin.add(0, 0, 3));
        SpearCombat.charge(player, stack, SpearMaterial.IRON, SpearMaterial.IRON.windup + SpearMaterial.IRON.damageTicks);
        h.assertTrue(fresh.getHealth() == fresh.getMaxHealth(), "Holding the exhausted spear cannot restart damage");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void jabPiercesInLineButNotThroughCover(GameTestHelper h) {
        var player = h.makeMockServerPlayerInLevel();
        var stack = new ItemStack(DesertArms.spear(SpearMaterial.IRON));
        stack.enchant(h.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                .getHolderOrThrow(R196Enchantments.key("lunge")), 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.setNoGravity(true);
        Vec3 origin = h.absolutePos(new BlockPos(2, 3, 1)).getBottomCenter();
        player.moveTo(origin, 0, 0);
        h.runAfterDelay(30, () -> {
            // The embedded connection needs explicit player ticks to advance the attack cooldown.
            for (int tick = 0; tick < 30 && player.getAttackStrengthScale(.5F) < 1; tick++) player.doTick();
            player.moveTo(origin, 0, 0);
            var close = target(h, origin.add(0, 0, .6));
            var first = target(h, origin.add(0, 0, 2.5));
            var second = target(h, origin.add(0, 0, 3.3));
            var hidden = target(h, origin.add(0, 0, 5));
            var wall = BlockPos.containing(player.getEyePosition().add(0, 0, 4));
            h.getLevel().setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
            float health = first.getHealth();
            h.assertTrue(player.getAttackStrengthScale(.5F) >= 1 && player.getMainHandItem().is(stack.getItem()), "Mock player has fully readied the spear");
            player.setDeltaMovement(Vec3.ZERO);
            SpearCombat.jab(player);
            h.assertTrue(first.getHealth() < health && second.getHealth() < health, "Piercing jab health " + first.getHealth()
                    + ", " + second.getHealth() + " from " + health + ", reach " + io.github.ningmeng123.mite.combat.SourcePlayerReach.sourceMeleeReach(player, first));
            h.assertTrue(close.getHealth() == health && hidden.getHealth() == health, "Jab respects dead zone and cover");
            h.assertTrue(player.getAttackStrengthScale(0F) < 1, "Jab starts material cooldown");
            h.assertTrue(player.getDeltaMovement().z > .4, "Lunge propels the player along the jab");
            var fresh = target(h, origin.add(0, 0, 3));
            SpearCombat.jab(player);
            h.assertTrue(fresh.getHealth() == fresh.getMaxHealth(), "A second jab cannot hit a fresh target during recovery");
            var wooden = DesertArms.spear(SpearMaterial.WOOD);
            h.assertFalse(player.getCooldowns().isOnCooldown(stack.getItem()) || player.getCooldowns().isOnCooldown(wooden),
                    "Jabbing leaves the hotbar and charge ready");
            stack.use(h.getLevel(), player, InteractionHand.MAIN_HAND);
            h.assertTrue(player.isUsingItem(), "A charge can start immediately after a jab");
            for (int i = 0; i <= SpearMaterial.IRON.jabTicks; i++) player.doTick();
            h.assertFalse(SpearCombat.beginJab(player), "The player must release the braced spear before jabbing");
            player.releaseUsingItem();
            h.assertTrue(player.getCooldowns().getCooldownPercent(wooden, 0F) == 1F, "Releasing starts shared charge recovery");
            h.assertTrue(SpearCombat.beginJab(player), "A fully readied jab works during charge recovery");
            h.assertTrue(player.getCooldowns().isOnCooldown(stack.getItem()), "Jabbing does not clear charge recovery");
            player.setItemInHand(InteractionHand.MAIN_HAND, wooden.getDefaultInstance());
            wooden.use(h.getLevel(), player, InteractionHand.MAIN_HAND);
            h.assertFalse(player.isUsingItem(), "Changing spear cannot bypass recovery");
            for (int i = 0; i < SpearMaterial.IRON.jabTicks - 1; i++) player.getCooldowns().tick();
            h.assertTrue(player.getCooldowns().isOnCooldown(wooden), "Iron charge is still recovering after 18 ticks");
            player.getCooldowns().tick();
            wooden.use(h.getLevel(), player, InteractionHand.MAIN_HAND);
            h.assertTrue(player.isUsingItem(), "A new charge is accepted after 19 ticks");
            player.releaseUsingItem();
            h.assertTrue(player.getCooldowns().isOnCooldown(stack.getItem()), "Releasing a wooden charge starts recovery on other spears");
            for (int i = 0; i < SpearMaterial.WOOD.jabTicks; i++) player.getCooldowns().tick();
            h.assertFalse(player.getCooldowns().isOnCooldown(wooden), "Wooden charge recovery ends after 13 ticks");
            h.getLevel().getServer().getPlayerList().remove(player);
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = "desert_charge_ai", timeoutTicks = 220)
    public static void ridersChargeAndShootFromTheirSeats(GameTestHelper h) {
        var level = h.getLevel();
        var origin = h.absolutePos(new BlockPos(8, 3, 6));
        for (BlockPos floor : BlockPos.betweenClosed(origin.offset(-5, -1, -4), origin.offset(5, -1, 16)))
            level.setBlockAndUpdate(floor, Blocks.SANDSTONE.defaultBlockState());
        var camel = DesertArms.CAMEL_HUSK.get().spawn(level, origin, MobSpawnType.SPAWN_EGG);
        var driver = (Husk) camel.getFirstPassenger();
        var archer = (Parched) camel.getPassengers().get(1);
        var dummy = EntityType.VILLAGER.create(level);
        dummy.moveTo(origin.offset(0, 0, 9).getBottomCenter());
        dummy.setNoAi(true);
        dummy.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        dummy.setHealth(200);
        level.addFreshEntity(dummy);
        var weapon = driver.getMainHandItem();
        int initialWear = weapon.getDamageValue();
        driver.setTarget(dummy);
        archer.setTarget(dummy);
        h.succeedWhen(() -> {
            h.assertTrue(driver.getVehicle() == camel && archer.getVehicle() == camel, "Both attackers stay mounted");
            h.assertTrue(weapon.getDamageValue() > initialWear, "Mounted driver must land a kinetic hit, distance "
                    + driver.distanceTo(dummy) + ", braced " + driver.getTicksUsingItem() + ", mount " + camel.position());
            h.assertTrue(dummy.hasEffect(MobEffects.WEAKNESS), "Rear archer must hit the same target with Weakness");
        });
    }

    @GameTest(template = "empty", batch = "zombie_horse_charge", timeoutTicks = 220)
    public static void zombieHorseRiderLandsAMountedSpearHit(GameTestHelper h) {
        var level = h.getLevel();
        var origin = h.absolutePos(new BlockPos(8, 3, 6));
        for (BlockPos floor : BlockPos.betweenClosed(origin.offset(-5, -1, -5), origin.offset(5, -1, 16)))
            level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
        var horse = DesertArms.ZOMBIE_HORSE_JOCKEY.get().spawn(level, origin, MobSpawnType.SPAWN_EGG);
        var rider = (Zombie) horse.getFirstPassenger();
        rider.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        var dummy = EntityType.VILLAGER.create(level);
        dummy.moveTo(origin.offset(0, 0, 9).getBottomCenter());
        dummy.setNoAi(true);
        level.addFreshEntity(dummy);
        rider.setTarget(dummy);
        var weapon = rider.getMainHandItem();
        int wear = weapon.getDamageValue();
        h.succeedWhen(() -> h.assertTrue(rider.getVehicle() == horse && weapon.getDamageValue() > wear, "Mounted zombie must land a spear hit"));
    }

    private static Zombie target(GameTestHelper h, Vec3 position) {
        var target = EntityType.ZOMBIE.create(h.getLevel());
        target.setPos(position);
        target.setNoAi(true);
        target.setNoGravity(true);
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        target.setHealth(100);
        h.getLevel().addFreshEntity(target);
        return target;
    }
}
