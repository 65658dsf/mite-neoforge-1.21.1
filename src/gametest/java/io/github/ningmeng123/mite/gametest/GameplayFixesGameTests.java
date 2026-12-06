package io.github.ningmeng123.mite.gametest;

import io.github.ningmeng123.mite.crafting.SourceVillagerTrades;
import io.github.ningmeng123.mite.enchantment.ConfiguredEnchantments;
import io.github.ningmeng123.mite.enchantment.R196BookAnvil;
import io.github.ningmeng123.mite.registry.MiteTools;
import io.github.ningmeng123.mite.rules.SourceVillagerTradeRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("mite_fixes")
@PrefixGameTestTemplate(false)
public final class GameplayFixesGameTests {
    @GameTest(template="empty")
    public static void jeiEligibilityMatchesRealSourceBookApplications(GameTestHelper h) {
        var registry = h.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        for (var item : new net.minecraft.world.item.Item[]{MiteTools.get("mithril_war_hammer"), Items.LEATHER_CHESTPLATE, Items.WOODEN_SWORD}) {
            ItemStack input = new ItemStack(item);
            for (var enchantment : registry.holders().toList()) {
                ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
                book.enchant(enchantment, 1);
                var plan = R196BookAnvil.plan(input, book);
                if (plan != null && plan.allowed() && !plan.output().isEmpty())
                    h.assertTrue(input.supportsEnchantment(enchantment), "JEI must list every successful book: " + item + " / " + enchantment.key());
            }
        }
        h.succeed();
    }

    @GameTest(template="empty")
    public static void mendingCannotBeAcquiredOrApplied(GameTestHelper h) {
        var mending = h.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.MENDING);
        h.assertFalse(ConfiguredEnchantments.enabled(mending), "Mending remains disabled for old configurations too");
        ItemStack tool = new ItemStack(Items.IRON_PICKAXE);
        h.assertFalse(tool.supportsEnchantment(mending), "JEI and native anvil reject Mending");
        tool.enchant(mending, 1);
        h.assertValueEqual(tool.getEnchantmentLevel(mending), 0, "New mutable components cannot acquire Mending");
        h.assertValueEqual(ConfiguredEnchantments.effectiveLevel(mending, 1), 0, "Saved Mending has no gameplay effect");
        var saved = net.minecraft.world.item.enchantment.ItemEnchantments.CODEC.parse(
                h.getLevel().registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE),
                com.google.gson.JsonParser.parseString("{\"levels\":{\"minecraft:mending\":1}}")) .getOrThrow();
        var book = new ItemStack(Items.ENCHANTED_BOOK);
        book.set(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS, saved);
        Villager seller = EntityType.VILLAGER.create(h.getLevel());
        seller.setVillagerData(seller.getVillagerData().setProfession(VillagerProfession.LIBRARIAN).setLevel(2));
        seller.getOffers().add(new MerchantOffer(new ItemCost(Items.EMERALD), book, 7, 1, 0F));
        h.assertTrue(seller.getOffers().stream().noneMatch(offer -> offer.getResult().getOrDefault(
                net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS,
                net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY).getLevel(mending) > 0),
                "Pre-upgrade Mending book trades cannot grant new disabled books");
        seller.discard();
        h.succeed();
    }

    @GameTest(template="empty")
    public static void freshAndSavedNovicesCannotSellBooksButApprenticesCan(GameTestHelper h) {
        var listing = SourceVillagerTradeRules.listings("librarian").stream()
                .filter(row -> row.kind() == SourceVillagerTradeRules.Kind.BOOK).findFirst().orElseThrow();
        for (int seed = 0; seed < 40; seed++) {
            Villager villager = EntityType.VILLAGER.create(h.getLevel());
            villager.setVillagerData(villager.getVillagerData().setProfession(VillagerProfession.LIBRARIAN).setLevel(1));
            villager.getRandom().setSeed(seed);
            var offers = villager.getOffers();
            h.assertTrue(offers.stream().noneMatch(offer -> offer.getResult().is(Items.ENCHANTED_BOOK)), "No native or source novice book");
            offers.add(new MerchantOffer(new ItemCost(Items.EMERALD), new ItemStack(Items.ENCHANTED_BOOK), 7, 1, 0F));
            h.assertTrue(villager.getOffers().stream().noneMatch(offer -> offer.getResult().is(Items.ENCHANTED_BOOK)), "Saved novice books are filtered");
            h.assertTrue(SourceVillagerTrades.create(villager, listing, villager.getRandom()) == null, "Direct source generation also respects rank");
            villager.setVillagerData(villager.getVillagerData().setLevel(2));
            h.assertTrue(SourceVillagerTrades.create(villager, listing, villager.getRandom()) != null, "Apprentice unlocks books");
            villager.discard();
        }
        h.succeed();
    }

    @GameTest(template="empty")
    public static void nativeWaterConversionRetainsPositiveEffects(GameTestHelper h) {
        Zombie zombie = h.spawn(EntityType.ZOMBIE, new BlockPos(2, 2, 2));
        zombie.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 2400, 1));
        zombie.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, MobEffectInstance.INFINITE_DURATION, 0));
        var saved = new net.minecraft.nbt.CompoundTag();
        zombie.addAdditionalSaveData(saved);
        saved.putInt("DrownedConversionTime", 0);
        zombie.readAdditionalSaveData(saved);
        zombie.tick();
        var drowned = h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Drowned.class, zombie.getBoundingBox().inflate(2))
                .stream().findFirst().orElseThrow();
        h.assertTrue(drowned.hasEffect(MobEffects.MOVEMENT_SPEED) && drowned.hasEffect(MobEffects.DAMAGE_BOOST), "Water conversion keeps both buffs");
        h.assertTrue(drowned.getEffect(MobEffects.DAMAGE_BOOST).isInfiniteDuration(), "Infinite duration is retained");
        h.assertValueEqual(drowned.getEffect(MobEffects.MOVEMENT_SPEED).getAmplifier(), 1, "Amplifier is retained");
        drowned.discard(); h.succeed();
    }

    @GameTest(template="empty", batch="wart_clock")
    public static void wartClockSurvivesReloadAndReachesBothMaturityBounds(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(net.minecraft.world.level.Level.NETHER);
        BlockPos pos = new BlockPos(8, 120, 8);
        var chunk = level.getChunkAt(pos);
        var clock = (net.minecraft.world.level.storage.ServerLevelData)level.getServer().overworld().getLevelData();
        long oldTime = level.getGameTime();
        var oldPlant = level.getBlockState(pos);
        var oldSoil = level.getBlockState(pos.below());
        var oldData = chunk.getExistingDataOrNull(io.github.ningmeng123.mite.survival.TimedCropGrowth.CLOCKS.get());
        int oldSpeed = level.getGameRules().getInt(net.minecraft.world.level.GameRules.RULE_RANDOMTICKING);
        try {
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.getChunk(x, z);
            level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_RANDOMTICKING).set(3, level.getServer());
            level.setBlock(pos.below(), Blocks.SOUL_SAND.defaultBlockState(), 2);
            for (int duration : new int[]{12_000, 48_000}) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                level.setBlock(pos, Blocks.NETHER_WART.defaultBlockState(), 2);
                var data = new io.github.ningmeng123.mite.survival.TimedCropGrowth.Data(java.util.List.of(
                        new io.github.ningmeng123.mite.survival.TimedCropGrowth.Entry(pos.asLong(), "minecraft:nether_wart", 0, duration)));
                var codec = io.github.ningmeng123.mite.survival.TimedCropGrowth.Data.CODEC;
                chunk.setData(io.github.ningmeng123.mite.survival.TimedCropGrowth.CLOCKS.get(),
                        codec.parse(net.minecraft.nbt.NbtOps.INSTANCE, codec.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, data).getOrThrow()).getOrThrow());
                io.github.ningmeng123.mite.survival.TimedCropGrowth.tickChunk(level, chunk);
                for (int tick = 1; tick <= duration; tick++) {
                    clock.setGameTime(level.getGameTime() + 1);
                    io.github.ningmeng123.mite.survival.TimedCropGrowth.tickChunk(level, chunk);
                    if (tick < duration) h.assertTrue(level.getBlockState(pos).getValue(net.minecraft.world.level.block.NetherWartBlock.AGE) < 3,
                            "Wart cannot mature before its persistent deadline");
                }
                h.assertValueEqual(level.getBlockState(pos).getValue(net.minecraft.world.level.block.NetherWartBlock.AGE), 3,
                        "Wart matures at the deadline in a dark Nether chunk");
            }
        } finally {
            level.setBlock(pos, oldPlant, 2); level.setBlock(pos.below(), oldSoil, 2);
            if (oldData == null) chunk.removeData(io.github.ningmeng123.mite.survival.TimedCropGrowth.CLOCKS.get());
            else chunk.setData(io.github.ningmeng123.mite.survival.TimedCropGrowth.CLOCKS.get(), oldData);
            clock.setGameTime(oldTime);
            level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_RANDOMTICKING).set(oldSpeed, level.getServer());
        }
        h.succeed();
    }

    @GameTest(template="empty")
    public static void touchingWaterAndLavaDoesNotClearMonsterBuffs(GameTestHelper h) {
        for (var fluid : new net.minecraft.world.level.block.Block[]{Blocks.WATER, Blocks.LAVA}) {
            var mob = h.spawn(EntityType.ZOMBIE, new BlockPos(2, 2, 2));
            mob.setNoAi(true); mob.setInvulnerable(true);
            h.setBlock(new BlockPos(2, 2, 2), fluid);
            mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 2400, 1));
            mob.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 2400, 0));
            mob.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 2400, 0));
            for (int tick = 0; tick < 40; tick++) mob.tick();
            h.assertTrue(mob.hasEffect(MobEffects.MOVEMENT_SPEED) && mob.hasEffect(MobEffects.DAMAGE_BOOST)
                    && mob.hasEffect(MobEffects.FIRE_RESISTANCE), "Fluid contact retains buffs: " + fluid);
            mob.discard(); h.setBlock(new BlockPos(2, 2, 2), Blocks.AIR);
        }
        h.succeed();
    }
}
