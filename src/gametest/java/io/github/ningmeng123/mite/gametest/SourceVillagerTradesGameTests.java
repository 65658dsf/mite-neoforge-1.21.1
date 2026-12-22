package io.github.ningmeng123.mite.gametest;

import com.mojang.authlib.GameProfile;
import io.github.ningmeng123.mite.crafting.SourceVillagerTrades;
import io.github.ningmeng123.mite.enchantment.R196EnchantmentCatalog;
import io.github.ningmeng123.mite.integration.VillagerRestockTiming;
import io.github.ningmeng123.mite.registry.MiteFoods;
import io.github.ningmeng123.mite.rules.SourceVillagerTradeRules;
import io.github.ningmeng123.mite.rules.SourceVillagerTradeRules.Kind;
import io.github.ningmeng123.mite.rules.SourceVillagerTradeRules.Listing;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.village.ReputationEventType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MerchantContainer;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.storage.ServerLevelData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real registered items, native quotes, payment clicks, villager persistence and restock. @author NingMeng123 */
@GameTestHolder("mite_trades")
@PrefixGameTestTemplate(false)
public final class SourceVillagerTradesGameTests {
    @GameTest(template = "ranged_027")
    public static void clericPromotionsAppendTwoIndependentBookRolls(GameTestHelper helper) {
        var rolls = new ArrayDeque<Boolean>();
        var controlled = new LegacyRandomSource(196L) {
            @Override public boolean nextBoolean() { return rolls.removeFirst(); }
        };
        class Trader extends Villager {
            List<MerchantOffer> regularStock;
            Trader(VillagerProfession profession) {
                super(EntityType.VILLAGER, helper.getLevel());
                setVillagerData(getVillagerData().setProfession(profession));
            }
            @Override public RandomSource getRandom() { return controlled; }
            @Override protected void updateTrades() {
                super.updateTrades();
                regularStock = List.copyOf(offers);
            }
            void promote() {
                int rank = getVillagerData().getLevel();
                setVillagerXp(VillagerData.getMaxXpPerLevel(rank));
                notifyTrade(getOffers().getFirst());
                for (int tick = 0; tick < 40; tick++) customServerAiStep();
                helper.assertValueEqual(getVillagerData().getLevel(), rank + 1, "Trading triggered a promotion");
            }
        }

        var cleric = new Trader(VillagerProfession.CLERIC);
        var offers = cleric.getOffers();
        helper.assertTrue(offers.stream().noneMatch(o -> o.getResult().is(Items.ENCHANTED_BOOK)), "No novice books");
        record Outcome(boolean first, boolean second, int books) {}
        for (var outcome : List.of(new Outcome(true, false, 1), new Outcome(false, false, 0),
                new Outcome(false, true, 1), new Outcome(true, true, 2))) {
            rolls.add(outcome.first());
            rolls.add(outcome.second());
            cleric.promote();
            helper.assertTrue(rolls.isEmpty(), "Each promotion consumes both independent rolls");
            int regular = cleric.regularStock.size();
            helper.assertValueEqual(offers.size(), regular + outcome.books(), "Only successful rolls add offers");
            helper.assertTrue(offers.subList(0, regular).equals(cleric.regularStock), "All prior and newly unlocked trades stay in order");
            for (var book : offers.subList(regular, offers.size())) {
                var result = book.getResult();
                helper.assertTrue(result.is(Items.ENCHANTED_BOOK) && !result.get(DataComponents.STORED_ENCHANTMENTS).isEmpty(),
                        "Each extra offer sells an enchanted book");
                helper.assertTrue(book.getBaseCostA().is(Items.BOOK) && book.getCostB().is(Items.EMERALD), "Standard book price slots");
            }
        }
        var loaded = new Trader(VillagerProfession.CLERIC);
        loaded.load(cleric.saveWithoutId(new CompoundTag()));
        helper.assertValueEqual(loaded.getOffers().size(), offers.size(), "Reload keeps the exact stock size");
        loaded.getPersistentData().putLong(VillagerRestockTiming.RESTOCK_AT, helper.getLevel().getGameTime());
        loaded.restock();
        helper.assertValueEqual(loaded.getOffers().getFirst().getUses(), 0, "The restock completed");
        helper.assertValueEqual(loaded.getOffers().stream().filter(o -> o.getResult().is(Items.ENCHANTED_BOOK)).count(),
                4L, "Books accumulate across ranks and survive reload and restock without rerolling");
        var farmer = new Trader(VillagerProfession.FARMER);
        farmer.promote();
        helper.assertTrue(farmer.getOffers().equals(farmer.regularStock), "Other professions gain only their regular stock");
        cleric.discard();
        loaded.discard();
        farmer.discard();
        helper.succeed();
    }

    @GameTest(template = "ranged_027")
    public static void noviceFarmersBuyLemonsAlongsidePotatoesAndCarrots(GameTestHelper helper) {
        var farmer = new Villager(EntityType.VILLAGER, helper.getLevel());
        farmer.setVillagerData(farmer.getVillagerData().setProfession(VillagerProfession.FARMER));
        var offers = Arrays.stream(VillagerTrades.TRADES.get(VillagerProfession.FARMER).get(1))
                .map(listing -> listing.getOffer(farmer, farmer.getRandom()))
                .filter(Objects::nonNull).toList();
        Map.of(Items.WHEAT, 20, Items.POTATO, 26, Items.CARROT, 22, MiteFoods.LEMON.get(), 22).forEach((crop, price) -> {
            var purchases = offers.stream().filter(offer -> offer.getCostA().is(crop)).toList();
            helper.assertValueEqual(purchases.size(), 1, "One novice farmer listing for " + crop);
            var offer = purchases.getFirst();
            helper.assertTrue(ItemStack.matches(offer.getResult(), new ItemStack(Items.EMERALD)), "One emerald for " + crop);
            helper.assertValueEqual(offer.getMaxUses(), 16, "Trades per restock for " + crop);
            helper.assertValueEqual(offer.getXp(), 2, "Villager experience for " + crop);
            helper.assertValueEqual(offer.getCostA().getCount(), price, "Full price for " + crop);
            helper.assertFalse(offer.satisfiedBy(new ItemStack(crop, price - 1), ItemStack.EMPTY), "Reject underpayment for " + crop);
            try (Fixture f = new Fixture(helper, offer)) { f.payAndTake(); }
        });
        farmer.discard();
        helper.succeed();
    }

    @GameTest(template = "ranged_027")
    public static void allNativeCropAndMaterialPurchasesKeepTheirFullPrices(GameTestHelper helper) {
        var villager = new Villager(EntityType.VILLAGER, helper.getLevel());
        var tested = new HashSet<Item>();
        VillagerTrades.TRADES.forEach((profession, ranks) -> {
            villager.setVillagerData(villager.getVillagerData().setProfession(profession));
            for (var listings : ranks.values()) for (var listing : listings) {
                if (!(listing instanceof VillagerTrades.EmeraldForItems)) continue;
                var offer = listing.getOffer(villager, villager.getRandom());
                var base = offer.getBaseCostA();
                helper.assertTrue(ItemStack.matches(base, offer.getCostA()), "Undiscounted payment equals " + base);
                if (base.getCount() <= base.getMaxStackSize() || !tested.add(base.getItem())) continue;
                try (Fixture f = new Fixture(helper, offer)) { f.payAndTake(); }
            }
        });
        helper.assertTrue(tested.containsAll(Set.of(Items.WHITE_WOOL, Items.STONE, Items.ROTTEN_FLESH, Items.FLINT,
                Items.GLASS_BOTTLE, Items.POTATO, Items.CARROT, MiteFoods.LEMON.get())), "Cross-profession purchases covered");
        villager.discard();
        helper.succeed();
    }

    @GameTest(template = "ranged_027")
    public static void combinedDiscountsNeverChargeLessThanHalfTheBasePrice(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var villager = new Villager(EntityType.VILLAGER, helper.getLevel());
        villager.setVillagerData(villager.getVillagerData().setProfession(VillagerProfession.FARMER));
        var offers = new MerchantOffers();
        var odd = new MerchantOffer(new ItemCost(Items.EMERALD, 9), Optional.of(new ItemCost(Items.BOOK)),
                new ItemStack(Items.CLOCK), 7, 1, .05F);
        var even = new MerchantOffer(new ItemCost(Items.WHEAT, 10), new ItemStack(Items.EMERALD), 7, 1, .05F);
        var small = new MerchantOffer(new ItemCost(Items.EMERALD), new ItemStack(Items.BREAD), 7, 1, .05F);
        var partial = new MerchantOffer(new ItemCost(Items.EMERALD, 10), new ItemStack(Items.APPLE), 7, 1, 0F);
        offers.add(odd);
        offers.add(even);
        offers.add(small);
        offers.add(partial);
        villager.setOffers(offers);
        villager.onReputationEventFrom(ReputationEventType.ZOMBIE_VILLAGER_CURED, player);
        player.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, 200));
        villager.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertValueEqual(odd.getCostA().getCount(), 5, "Nine emeralds round up to five");
        helper.assertValueEqual(even.getCostA().getCount(), 5, "Buying goods also respects half price");
        helper.assertValueEqual(small.getCostA().getCount(), 1, "A single item remains payable");
        helper.assertValueEqual(partial.getCostA().getCount(), 7, "A smaller discount stays unchanged");
        helper.assertFalse(odd.satisfiedBy(new ItemStack(Items.EMERALD, 4), new ItemStack(Items.BOOK)), "Underpayment fails");
        var payment = new ItemStack(Items.EMERALD, 5);
        var book = new ItemStack(Items.BOOK);
        helper.assertTrue(odd.take(payment, book) && payment.isEmpty() && book.isEmpty(), "Both displayed costs are collected");
        villager.setTradingPlayer(null);
        helper.assertValueEqual(odd.getCostA().getCount(), 9, "Closing the screen clears the player's discount");
        var attacker = helper.makeMockPlayer(GameType.SURVIVAL);
        villager.onReputationEventFrom(ReputationEventType.VILLAGER_HURT, attacker);
        villager.mobInteract(attacker, InteractionHand.MAIN_HAND);
        helper.assertTrue(odd.getCostA().getCount() > 9, "Negative reputation still raises prices");
        villager.discard();
        helper.succeed();
    }

    @GameTest(template = "ranged_027")
    public static void playerReputationScalesPositiveAndNegativeMemoriesSeparately(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        Villager villager = new Villager(EntityType.VILLAGER, helper.getLevel());
        villager.onReputationEventFrom(ReputationEventType.TRADE, player);
        helper.assertValueEqual(villager.getPlayerReputation(player), 1, "One trade gives one point");
        villager.onReputationEventFrom(ReputationEventType.ZOMBIE_VILLAGER_CURED, player);
        helper.assertValueEqual(villager.getPlayerReputation(player), 63, "Curing adds 62 whole points");
        villager.onReputationEventFrom(ReputationEventType.VILLAGER_HURT, player);
        helper.assertValueEqual(villager.getPlayerReputation(player), 13, "A hit costs 50 even with positive memories");
        villager.onReputationEventFrom(ReputationEventType.VILLAGER_KILLED, player);
        helper.assertValueEqual(villager.getPlayerReputation(player), -237, "Witnessing a kill costs another 250");

        Villager loaded = new Villager(EntityType.VILLAGER, helper.getLevel());
        loaded.load(villager.saveWithoutId(new CompoundTag()));
        helper.assertValueEqual(loaded.getPlayerReputation(player), -237, "Reload preserves the effective score");
        loaded.getGossips().decay();
        helper.assertValueEqual(loaded.getPlayerReputation(player), -98, "Daily decay acts on the original memories");
        helper.succeed();
    }

    @GameTest(template="ranged_027")
    public static void everyReachableSourceListingBuildsALegalQuoteWithTheActualRegisteredItems(GameTestHelper helper) {
        Villager villager=new Villager(EntityType.VILLAGER,helper.getLevel());
        villager.setVillagerData(villager.getVillagerData().setLevel(2));
        helper.assertValueEqual(SourceVillagerTradeRules.listings().size(),75,"All source q candidates, including eight priest services, are enumerated");
        for(Listing listing:SourceVillagerTradeRules.listings()) for(int seed=0;seed<16;seed++) {
            MerchantOffer quote=SourceVillagerTrades.create(villager,listing,RandomSource.create(seed));
            helper.assertFalse(quote.getResult().isEmpty(),"Source listing resolves a registered output: "+listing.id());
            helper.assertValueEqual(quote.getMaxUses(),7,"Source quotes start with seven uses");
            helper.assertTrue(quote.satisfiedBy(quote.getCostA(), quote.getCostB()), "Both displayed payments satisfy " + listing.id());
            if (listing.kind() == Kind.BUY || listing.kind() == Kind.SELL) {
                int expected = listing.rollCount(RandomSource.create(seed)::nextInt);
                helper.assertValueEqual(quote.getCostA().getCount(), Math.max(1, expected), "Original cost for " + listing.id());
                helper.assertValueEqual(quote.getResult().getCount(), Math.max(1, -expected), "Original result for " + listing.id());
            }
            if(listing.kind()==Kind.BOOK) {
                var enchantments=quote.getResult().get(DataComponents.STORED_ENCHANTMENTS);
                helper.assertTrue(enchantments!=null&&enchantments.entrySet().size()==1,"A source librarian generates exactly one actual stored enchantment");
            }
        }
        villager.discard();helper.succeed();
    }

    @GameTest(template="ranged_027")
    public static void nativeGetOffersAddsSourceStockOnceAndSavedVillagersKeepUsesThroughReloadAndRestock(GameTestHelper helper) {
        for(String profession:new String[]{"farmer","fisherman","shepherd","fletcher","librarian","cartographer","cleric","toolsmith","weaponsmith","armorer","butcher","leatherworker"}) {
            Villager villager=new Villager(EntityType.VILLAGER,helper.getLevel());
            villager.setVillagerData(villager.getVillagerData().setProfession(BuiltInRegistries.VILLAGER_PROFESSION.get(ResourceLocation.withDefaultNamespace(profession))));
            MerchantOffers quotes=villager.getOffers();
            MerchantOffer source=sourceOffer(helper,villager);
            int count=quotes.size();source.increaseUses();
            for(int i=0;i<5;i++) helper.assertValueEqual(villager.getOffers().size(),count,"Repeated native reads never reroll source stock");
            CompoundTag saved=new CompoundTag();villager.saveWithoutId(saved);
            Villager loaded=new Villager(EntityType.VILLAGER,helper.getLevel());loaded.load(saved);
            helper.assertValueEqual(loaded.getOffers().size(),count,"Real entity NBT preserves the source-generation stamp and complete offers");
            helper.assertValueEqual(sourceOffer(helper,loaded).getUses(),1,"The recorded source offer's uses survive an actual native save/load");
            loaded.restock();
            helper.assertValueEqual(sourceOffer(helper,loaded).getUses(),1,"Used stock from a legacy save also starts a cooldown");
            var clock = (ServerLevelData)helper.getLevel().getLevelData();
            long start = clock.getGameTime();
            try {
                clock.setGameTime(start + 48_000);
                helper.assertTrue(loaded.shouldRestock(), "Saved stock becomes eligible after forty minutes");
                loaded.restock();
            } finally {
                clock.setGameTime(start);
            }
            helper.assertValueEqual(loaded.getOffers().size(),count,"Restock refreshes existing goods without duplicating them");
            helper.assertValueEqual(sourceOffer(helper,loaded).getUses(),0,"Source offers refill with the rest of the stock");
            villager.discard();loaded.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "ranged_027")
    public static void allRanksWaitFortyMinutesFromTheFirstSaleAndMastersKeepTheirStockList(GameTestHelper helper) {
        var level = helper.getLevel();
        var clock = (ServerLevelData)level.getLevelData();
        long previousTime = level.getGameTime();
        long previousDay = level.getDayTime();
        long start = previousTime + 100_000;
        try {
            for (int rank = 1; rank <= VillagerData.MAX_VILLAGER_LEVEL; rank++) {
                clock.setGameTime(start);
                level.setDayTime(3000);
                var villager = new Villager(EntityType.VILLAGER, level);
                villager.setVillagerData(villager.getVillagerData().setProfession(VillagerProfession.FARMER).setLevel(rank));
                var offer = new MerchantOffer(new ItemCost(Items.EMERALD, 3), new ItemStack(Items.STICK), 2, 1, .05F);
                var stock = new MerchantOffers();
                stock.add(offer);
                villager.setOffers(stock);
                int count = villager.getOffers().size();
                helper.assertFalse(villager.shouldRestock(), "Full stock cannot refill");
                villager.notifyTrade(offer);
                level.setDayTime(51_000);
                helper.assertFalse(villager.shouldRestock(), "Skipping two days cannot refill rank " + rank);
                helper.assertValueEqual(offer.getUses(), 1, "Checking on a new day leaves stock alone");

                clock.setGameTime(start + 24_000);
                villager.notifyTrade(offer);
                var loaded = new Villager(EntityType.VILLAGER, level);
                loaded.load(villager.saveWithoutId(new CompoundTag()));
                var soldOut = loaded.getOffers().getFirst();
                int demand = soldOut.getDemand();
                clock.setGameTime(start + 47_999);
                helper.assertFalse(loaded.shouldRestock(), "Still cooling down after reload at rank " + rank);
                loaded.restock();
                helper.assertTrue(soldOut.isOutOfStock(), "Direct restock cannot bypass the last tick");
                clock.setGameTime(start + 48_000);
                helper.assertTrue(loaded.shouldRestock(), "Neither the second sale nor reloading restarted the timer");
                helper.assertTrue(soldOut.isOutOfStock(), "A daily demand reset cannot refill ahead of actual work");
                loaded.restock();
                helper.assertValueEqual(soldOut.getUses(), 0, "Stock refills on the boundary");
                helper.assertValueEqual(soldOut.getDemand(), demand + 2, "The actual sales update demand once");
                helper.assertValueEqual(loaded.getOffers().size(), count, "Restock adds no trades at rank " + rank);
                loaded.notifyTrade(soldOut);
                helper.assertFalse(loaded.shouldRestock(), "The next sale starts a fresh cycle");
                clock.setGameTime(start + 96_000);
                helper.assertTrue(loaded.shouldRestock(), "The second refill is available after another forty minutes");
                loaded.restock();
                helper.assertValueEqual(loaded.getOffers().size(), count, "Continued trade alone does not unlock new offers");
                villager.discard();
                loaded.discard();
            }
        } finally {
            clock.setGameTime(previousTime);
            level.setDayTime(previousDay);
        }
        helper.succeed();
    }

    @GameTest(template="ranged_027")
    public static void curingAMasterKeepsTheOffersAndOriginalRestockDeadline(GameTestHelper helper) {
        var level = helper.getLevel();
        var clock = (ServerLevelData)level.getLevelData();
        long start = level.getGameTime();
        try {
            var master = helper.spawn(EntityType.VILLAGER, new BlockPos(2, 2, 2));
            master.setVillagerData(master.getVillagerData().setProfession(VillagerProfession.FARMER)
                    .setLevel(VillagerData.MAX_VILLAGER_LEVEL));
            int count = master.getOffers().size();
            master.notifyTrade(master.getOffers().getFirst());
            var zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(3, 2, 2));
            zombie.killedEntity(level, master);
            var infected = helper.findOneEntity(EntityType.ZOMBIE_VILLAGER);
            var saved = infected.saveWithoutId(new CompoundTag());
            clock.setGameTime(start + 24_000);
            infected.load(saved);
            var player = healer(helper, GameType.SURVIVAL);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 2));
            infected.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200));
            player.interactOn(infected, InteractionHand.MAIN_HAND);
            helper.assertTrue(infected.isRemoved(), "Enchanted apple cures during the interaction without a tick");
            helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "Survival consumes exactly one enchanted apple");
            var cured = helper.findOneEntity(EntityType.VILLAGER);
            helper.assertValueEqual(cured.getVillagerData().getLevel(), VillagerData.MAX_VILLAGER_LEVEL, "Curing preserves mastery");
            helper.assertValueEqual(cured.getOffers().size(), count, "Curing does not reroll the master's source stock");
            helper.assertFalse(cured.shouldRestock(), "Curing cannot skip the remaining twenty minutes");
            helper.assertValueEqual(cured.getOffers().getFirst().getUses(), 1, "Curing preserves the sale");
            clock.setGameTime(start + 48_000);
            helper.assertTrue(cured.shouldRestock(), "The original deadline survives conversion in both directions");
            cured.restock();
            helper.assertValueEqual(cured.getOffers().size(), count, "Cured master restocks existing offers only");
            cured.discard();
            zombie.discard();
        } finally {
            clock.setGameTime(start);
        }
        helper.succeed();
    }

    @GameTest(template = "ranged_027")
    public static void enchantedCureRequiresWeaknessAndSupportsTheOffHandInCreative(GameTestHelper helper) {
        var zombie = helper.spawn(EntityType.ZOMBIE_VILLAGER, new BlockPos(2, 2, 2));
        var player = healer(helper, GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.ENCHANTED_GOLDEN_APPLE));
        helper.assertTrue(player.interactOn(zombie, InteractionHand.MAIN_HAND).consumesAction(), "An invalid cure does not start eating");
        helper.assertTrue(zombie.isAlive() && !zombie.isConverting(), "Without Weakness the zombie remains unchanged");
        helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "A failed cure costs nothing");

        var creative = healer(helper, GameType.CREATIVE);
        creative.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.ENCHANTED_GOLDEN_APPLE));
        zombie.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200));
        creative.interactOn(zombie, InteractionHand.OFF_HAND);
        helper.assertTrue(zombie.isRemoved(), "Off-hand use also cures instantly");
        helper.assertValueEqual(creative.getOffhandItem().getCount(), 1, "Creative players keep the apple");
        helper.findOneEntity(EntityType.VILLAGER).discard();
        helper.succeed();
    }

    @GameTest(template = "ranged_027")
    public static void ordinaryGoldenAppleStillUsesTheVanillaCureTimer(GameTestHelper helper) {
        var zombie = helper.spawn(EntityType.ZOMBIE_VILLAGER, new BlockPos(2, 2, 2));
        var player = healer(helper, GameType.SURVIVAL);
        zombie.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GOLDEN_APPLE));
        player.interactOn(zombie, InteractionHand.MAIN_HAND);
        int ticks = zombie.saveWithoutId(new CompoundTag()).getInt("ConversionTime");
        helper.assertTrue(zombie.isConverting() && ticks >= 3600 && ticks <= 6000, "An ordinary apple still takes 3–5 minutes");
        helper.assertTrue(player.getMainHandItem().isEmpty(), "Survival consumes the ordinary golden apple");
        zombie.discard();
        helper.succeed();
    }

    @GameTest(template = "ranged_027")
    public static void enchantedCureHonorsConversionHooksAndCreditsThePlayer(GameTestHelper helper) {
        var zombie = helper.spawn(EntityType.ZOMBIE_VILLAGER, new BlockPos(2, 2, 2));
        var player = healer(helper, GameType.SURVIVAL);
        zombie.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.ENCHANTED_GOLDEN_APPLE));
        Consumer<LivingConversionEvent.Pre> defer = event -> {
            if (event.getEntity() == zombie && event.getOutcome() == EntityType.VILLAGER) {
                event.setConversionTimer(100);
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(LivingConversionEvent.Pre.class, defer);
        try {
            player.interactOn(zombie, InteractionHand.MAIN_HAND);
        } finally {
            NeoForge.EVENT_BUS.unregister(defer);
        }
        var saved = zombie.saveWithoutId(new CompoundTag());
        helper.assertTrue(zombie.isAlive() && zombie.isConverting(), "A deferred conversion remains pending");
        helper.assertValueEqual(saved.getInt("ConversionTime"), 100, "The mod's timer is honored");
        helper.assertValueEqual(saved.getUUID("ConversionPlayer"), player.getUUID(), "The native cure retains the player");
        helper.assertTrue(player.getMainHandItem().isEmpty(), "The last apple in the stack is consumed");
        zombie.discard();
        helper.succeed();
    }

    @GameTest(template="ranged_027")
    public static void anExistingVillagerKeepsAuthoredModernOffersWhileNewRanksOnlyAddSourceAttempts(GameTestHelper helper) {
        Villager villager=new Villager(EntityType.VILLAGER,helper.getLevel());
        villager.setVillagerData(villager.getVillagerData().setProfession(VillagerProfession.TOOLSMITH));
        MerchantOffer nativeMarker=new MerchantOffer(new ItemCost(Items.EMERALD,2),new ItemStack(Items.STICK),12,4,.05F);
        MerchantOffers authored=new MerchantOffers();authored.add(nativeMarker);villager.setOffers(authored);
        villager.getOffers();
        helper.assertTrue(villager.getOffers().getFirst()==nativeMarker,"Source stock is appended without rewriting an existing modern offer");
        int initial=villager.getOffers().size();
        villager.setVillagerData(villager.getVillagerData().setLevel(2));villager.getOffers();
        int after=villager.getOffers().size();
        helper.assertTrue(after>=initial&&after<=initial+1,"One additional modern rank gives at most one nonduplicate source quote");
        villager.getOffers();helper.assertValueEqual(villager.getOffers().size(),after,"Rank-generated source stock is also idempotent");
        villager.discard();helper.succeed();
    }

    @GameTest(template="ranged_027")
    public static void jobLossAndTheSameJobReacquisitionRestoreSourceStockEvenWithoutAnUnemployedOfferRead(GameTestHelper helper) {
        for(boolean readWhileUnemployed:new boolean[]{false,true}) {
            Villager villager=new Villager(EntityType.VILLAGER,helper.getLevel());
            villager.setVillagerData(villager.getVillagerData().setProfession(VillagerProfession.TOOLSMITH));
            sourceOffer(helper,villager);
            helper.assertValueEqual(villager.getPersistentData().getCompound(SourceVillagerTrades.STATE).getList("known",8).size(),1,
                    "The original job has one generated source entry");
            villager.setVillagerData(villager.getVillagerData().setProfession(VillagerProfession.NONE));
            helper.assertFalse(villager.getPersistentData().contains(SourceVillagerTrades.STATE),
                    "Actual native job loss invalidates the source stamp immediately, independently of getOffers");
            if(readWhileUnemployed) helper.assertTrue(villager.getOffers().isEmpty(),"An unemployed villager has no native or source stock");
            villager.setVillagerData(villager.getVillagerData().setProfession(VillagerProfession.TOOLSMITH));
            int count=villager.getOffers().size();
            sourceOffer(helper,villager);
            helper.assertValueEqual(villager.getPersistentData().getCompound(SourceVillagerTrades.STATE).getList("known",8).size(),1,
                    "The new employment gets one fresh source entry rather than inheriting an obsolete level stamp");
            Villager loaded=new Villager(EntityType.VILLAGER,helper.getLevel());
            loaded.load(villager.saveWithoutId(new CompoundTag()));
            helper.assertValueEqual(loaded.getOffers().size(),count,"Loading the new job preserves its generated stock without rerolling");
            sourceOffer(helper,loaded);
            villager.discard();loaded.discard();
        }
        helper.succeed();
    }

    @GameTest(template="ranged_027")
    public static void librarianBookPricesKeepTheBookAndAllEmeraldsInSeparateSlots(GameTestHelper helper) {
        Villager villager=new Villager(EntityType.VILLAGER,helper.getLevel());
        villager.setVillagerData(villager.getVillagerData().setLevel(2));
        Listing listing=SourceVillagerTradeRules.listings().stream().filter(l->l.kind()==Kind.BOOK).findFirst().orElseThrow();
        Set<Integer> boundaries=new HashSet<>(Set.of(32,33,64,65,71));
        for(int seed=0;seed<100000&&!boundaries.isEmpty();seed++) {
            RandomSource oracle=RandomSource.create(seed);
            var definition=R196EnchantmentCatalog.definitions().get(oracle.nextInt(38));
            int maximum=definition.resourceId().equals("minecraft:protection")?4:definition.maxLevel();
            int level=oracle.nextInt(maximum)+1;
            int price=2+oracle.nextInt(5+level*10)+3*level;
            if(!boundaries.remove(price))continue;
            MerchantOffer quote=SourceVillagerTrades.create(villager,listing,RandomSource.create(seed));
            helper.assertTrue(quote.getCostA().is(Items.BOOK) && quote.getCostA().getCount() == 1, "All book offers consume a book");
            helper.assertTrue(quote.getCostB().is(Items.EMERALD), "Emeralds occupy the second slot");
            helper.assertValueEqual(quote.getCostB().getCount(), price, "Full emerald price " + price);
            try(Fixture f=new Fixture(helper,quote)) { f.payAndTake(); }
        }
        helper.assertTrue(boundaries.isEmpty(),"Independent seeded samples cover 32/33/64/65/71 authored-price boundaries");
        villager.discard();helper.succeed();
    }

    @GameTest(template = "ranged_027")
    public static void oldSourceStockRestoresOnlyRecognizableClampedPricesOnce(GameTestHelper helper) {
        record Saved(VillagerProfession profession, Item item, int oldPrice, int restoredPrice) {}
        for (var saved : new Saved[]{new Saved(VillagerProfession.FARMER, Items.WHEAT, 16, 18),
                new Saved(VillagerProfession.SHEPHERD, Items.WHITE_WOOL, 8, 14),
                new Saved(VillagerProfession.LIBRARIAN, Items.ENCHANTED_BOOK, 32, 64)}) {
            var villager = new Villager(EntityType.VILLAGER, helper.getLevel());
            villager.setVillagerData(villager.getVillagerData().setProfession(saved.profession()).setLevel(2));
            var profession = BuiltInRegistries.VILLAGER_PROFESSION.getKey(saved.profession());
            var listing = SourceVillagerTradeRules.listings(profession.getPath()).stream()
                    .filter(l -> l.item().equals(BuiltInRegistries.ITEM.getKey(saved.item()).toString())).findFirst().orElseThrow();
            boolean book = listing.kind() == Kind.BOOK;
            var result = SourceVillagerTrades.create(villager, listing, RandomSource.create(196)).getResult();
            var old = new MerchantOffer(new ItemCost(book ? Items.EMERALD : saved.item(), saved.oldPrice()),
                    book ? Optional.of(new ItemCost(Items.EMERALD, 32)) : Optional.empty(), result, 3, 7, 1, 0F, 2);
            var marker = new MerchantOffer(new ItemCost(Items.WHEAT, 16), new ItemStack(Items.EMERALD), 16, 2, .05F);
            var offers = new MerchantOffers();
            offers.add(marker);
            offers.add(old);
            villager.setOffers(offers);
            var state = new CompoundTag();
            state.putString("profession", profession.toString());
            state.putInt("level", 2);
            var known = new ListTag();
            known.add(StringTag.valueOf(listing.id()));
            state.put("known", known);
            villager.getPersistentData().put(SourceVillagerTrades.STATE, state);
            var restored = villager.getOffers().get(1);
            helper.assertTrue(offers.getFirst() == marker && offers.size() == 2, "Unrelated offers stay intact");
            helper.assertTrue(ItemStack.matches(restored.getResult(), result), "Original result and enchantments retained");
            helper.assertValueEqual(restored.getUses(), 3, "Recorded uses retained");
            helper.assertValueEqual(restored.getDemand(), 2, "Demand retained");
            if (book) helper.assertTrue(restored.getCostA().is(Items.BOOK), "The book is required again");
            helper.assertValueEqual((book ? restored.getCostB() : restored.getCostA()).getCount(), saved.restoredPrice(),
                    "Restore the known price without inventing a new roll");
            helper.assertTrue(villager.getOffers().get(1) == restored, "Reading offers again keeps the restored quote");
            var loaded = new Villager(EntityType.VILLAGER, helper.getLevel());
            loaded.load(villager.saveWithoutId(new CompoundTag()));
            var reloaded = loaded.getOffers().get(1);
            helper.assertTrue(reloaded.satisfiedBy(restored.getCostA(), restored.getCostB()) && reloaded.getUses() == 3,
                    "The same visible payments and uses survive saving");
            villager.discard();
            loaded.discard();
        }
        helper.succeed();
    }

    @GameTest(template="ranged_027")
    public static void nativeTradeClicksPayForSourceCopperAndFourGravelProcessingExactlyOnce(GameTestHelper helper) {
        Villager villager=new Villager(EntityType.VILLAGER,helper.getLevel());
        for(Listing listing:SourceVillagerTradeRules.listings().stream().filter(l->l.item().equals("mite:copper_pickaxe")||l.kind()==Kind.GRAVEL).toList()) {
            MerchantOffer quote=SourceVillagerTrades.create(villager,listing,RandomSource.create(15));
            try(Fixture f=new Fixture(helper,quote)) { f.payAndTake(); }
        }
        villager.discard();helper.succeed();
    }

    private static Player healer(GameTestHelper helper, GameType mode) {
        var player = helper.makeMockPlayer(mode);
        mode.updatePlayerAbilities(player.getAbilities());
        player.moveTo(helper.absolutePos(new BlockPos(1, 2, 2)).getBottomCenter());
        return player;
    }

    private static MerchantOffer sourceOffer(GameTestHelper helper, Villager villager) {
        MerchantOffers quotes=villager.getOffers();
        var known=villager.getPersistentData().getCompound(SourceVillagerTrades.STATE).getList("known",8);
        helper.assertValueEqual(known.size(),1,"A first-rank employment records exactly one source listing");
        String selected=known.getString(0);
        Listing listing=SourceVillagerTradeRules.listings().stream().filter(entry -> entry.id().equals(selected)).findFirst().orElse(null);
        helper.assertTrue(listing!=null || selected.equals("fallback_gold"),"The saved source listing is reachable: "+selected);
        var item=listing==null ? Items.GOLD_INGOT : BuiltInRegistries.ITEM.get(ResourceLocation.parse(listing.item()));
        boolean purchase=listing==null || listing.kind()==Kind.BUY;
        var matching=quotes.stream().filter(offer -> offer.getMaxUses()==7 && (purchase
                ? offer.getBaseCostA().is(item) && offer.getResult().is(Items.EMERALD) : offer.getResult().is(item))).toList();
        helper.assertValueEqual(matching.size(),1,"The saved source listing resolves one actual seven-use quote: "+describe(villager,quotes));
        return matching.getFirst();
    }

    private static String describe(Villager villager, MerchantOffers quotes) {
        return villager.getPersistentData().getCompound(SourceVillagerTrades.STATE)+" "+quotes.stream().map(offer ->
                BuiltInRegistries.ITEM.getKey(offer.getBaseCostA().getItem())+"->"+BuiltInRegistries.ITEM.getKey(offer.getResult().getItem())
                +" max="+offer.getMaxUses()+" uses="+offer.getUses()).toList();
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;final ServerPlayer player;final EmbeddedChannel channel;final Villager villager;
        final MerchantOffer quote;final MerchantMenu menu;final MerchantContainer payments;
        Fixture(GameTestHelper helper,MerchantOffer quote) {
            this.helper=helper;this.quote=quote;
            var cookie=CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(),"mite-source-trade"),false);
            player=new ServerPlayer(helper.getLevel().getServer(),helper.getLevel(),cookie.gameProfile(),cookie.clientInformation());
            Connection connection=new Connection(PacketFlow.SERVERBOUND);channel=new EmbeddedChannel(connection);
            player.server.getPlayerList().placeNewPlayer(connection,player,cookie);player.setGameMode(GameType.SURVIVAL);
            player.moveTo(helper.absolutePos(new BlockPos(2,4,2)).getCenter());player.setNoGravity(true);player.getInventory().clearContent();
            villager=new Villager(EntityType.VILLAGER,helper.getLevel());villager.setNoAi(true);
            villager.setVillagerData(villager.getVillagerData().setProfession(VillagerProfession.NONE).setLevel(2));
            villager.moveTo(player.position().add(1,0,0));helper.getLevel().addFreshEntity(villager);
            MerchantOffers offers=new MerchantOffers();offers.add(quote);villager.setOffers(offers);villager.setTradingPlayer(player);
            menu=new MerchantMenu(91,player.getInventory(),villager);player.containerMenu=menu;
            payments=(MerchantContainer)menu.getSlot(0).container;menu.setSelectionHint(0);
        }
        void payAndTake() {
            int slot = 9;
            for (var payment : new ItemStack[]{quote.getCostA().copy(), quote.getCostB().copy()}) {
                while (!payment.isEmpty()) player.getInventory().setItem(slot++, payment.split(payment.getMaxStackSize()));
            }
            menu.tryMoveItems(0);
            helper.assertTrue(ItemStack.matches(payments.getItem(0), quote.getCostA()), "Autofill combines the whole primary payment");
            helper.assertTrue(ItemStack.matches(payments.getItem(1), quote.getCostB()), "Autofill combines the whole secondary payment");
            helper.assertTrue(ItemStack.matches(menu.getSlot(2).getItem(),quote.assemble()),"Actual native input slots can preview the complete source quote");
            menu.clicked(2,0,ClickType.PICKUP,player);
            helper.assertTrue(ItemStack.matches(menu.getCarried(),quote.assemble()),"Native result pickup delivers precisely the paid source output and its components");
            helper.assertValueEqual(quote.getUses(),1,"The real trade consumes one source offer use");
            helper.assertTrue(payments.getItem(0).isEmpty()&&payments.getItem(1).isEmpty(),"Exact visible native payment is consumed once");
            helper.assertTrue(menu.getSlot(2).getItem().isEmpty(),"The preview clears after payment is exhausted");
        }
        @Override public void close() {
            try {
                menu.setCarried(ItemStack.EMPTY);payments.clearContent();player.getInventory().clearContent();
                villager.setTradingPlayer(null);villager.discard();player.containerMenu=player.inventoryMenu;player.server.getPlayerList().remove(player);
            }finally{channel.finishAndReleaseAll();}
        }
    }
}
