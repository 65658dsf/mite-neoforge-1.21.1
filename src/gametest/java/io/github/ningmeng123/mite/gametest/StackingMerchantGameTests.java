package io.github.ningmeng123.mite.gametest;

import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import io.github.ningmeng123.mite.registry.MiteFoods;
import io.github.ningmeng123.mite.survival.PlayerExperience;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.stats.Stats;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MerchantContainer;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.TradeWithVillagerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Full merchant payments and results with ordinary R196 limits outside the menu. @author NingMeng123 */
@GameTestHolder("mite_trades")
@PrefixGameTestTemplate(false)
public final class StackingMerchantGameTests {
    private StackingMerchantGameTests() {}

    @GameTest(template = "ranged_027")
    public static void splitEmeraldBookPriceDisplaysAndChargesFortyInTheLeftSlot(GameTestHelper helper) {
        try (Fixture f = new Fixture(helper, 0)) {
            var book = new ItemStack(Items.ENCHANTED_BOOK);
            book.enchant(helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                    .getHolderOrThrow(Enchantments.SHARPNESS), 3);
            var split = new MerchantOffer(new ItemCost(Items.EMERALD, 32), Optional.of(new ItemCost(Items.EMERALD, 8)),
                    book, 2, 7, 1, 0F, 3);
            split.setSpecialPriceDiff(-4);
            f.villager.getOffers().add(split);
            var offer = f.menu.getOffers().get(1);
            helper.assertValueEqual(offer.getBaseCostA().getCount(), 40, "Full emerald price");
            helper.assertValueEqual(offer.getCostA().getCount(), 36, "The existing discount applies once");
            helper.assertValueEqual(offer.getDemand(), 3, "Demand survives the conversion");
            helper.assertTrue(offer.getItemCostB().isEmpty() && offer == f.menu.getOffers().get(1), "One stable payment");
            offer.resetSpecialPriceDiff();
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
            try {
                MerchantOffer.STREAM_CODEC.encode(buffer, offer);
                var client = MerchantOffer.STREAM_CODEC.decode(buffer);
                helper.assertTrue(ItemStack.matches(client.getCostA(), new ItemStack(Items.EMERALD, 40))
                        && client.getCostB().isEmpty(), "The client sees 40 emeralds on the left and nothing on the right");
            } finally { buffer.release(); }

            f.menu.setSelectionHint(1);
            var inventory = f.player.getInventory();
            inventory.setItem(9, new ItemStack(Items.EMERALD, 32));
            inventory.setItem(10, new ItemStack(Items.EMERALD, 7));
            f.menu.tryMoveItems(1);
            helper.assertTrue(f.container.getItem(2).isEmpty(), "39 emeralds cannot buy the book");
            inventory.setItem(11, new ItemStack(Items.EMERALD));
            f.menu.tryMoveItems(1);
            helper.assertValueEqual(f.container.getItem(0).getCount(), 40, "Autofill combines inventory stacks");
            helper.assertTrue(f.container.getItem(1).isEmpty(), "The second payment slot stays empty");
            f.menu.clicked(2, 0, ClickType.PICKUP, f.player);
            helper.assertTrue(ItemStack.matches(f.menu.getCarried(), book), "The original enchanted book is delivered");
            helper.assertTrue(f.container.getItem(0).isEmpty() && inventory.countItem(Items.EMERALD) == 0, "All 40 emeralds paid");
            var loaded = new Villager(EntityType.VILLAGER, helper.getLevel());
            loaded.load(f.villager.saveWithoutId(new CompoundTag()));
            var saved = loaded.getOffers().get(1);
            helper.assertTrue(saved.getCostA().getCount() == 40 && saved.getCostB().isEmpty() && saved.getUses() == 3,
                    "Reload retains the combined price and the original two uses plus this trade");
            loaded.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "ranged_027")
    public static void distinctOrOversizedPaymentsKeepBothSlots(GameTestHelper helper) {
        try (Fixture f = new Fixture(helper, 0)) {
            var emeralds = new ItemCost(Items.EMERALD, 32);
            var named = new ItemCost(Items.EMERALD, 8).withComponents(b -> b.expect(DataComponents.CUSTOM_NAME, Component.literal("Token")));
            for (var second : List.of(new ItemCost(Items.BOOK), named, new ItemCost(Items.EMERALD, 68))) {
                var dual = new MerchantOffer(emeralds, Optional.of(second), new ItemStack(Items.ENCHANTED_BOOK), 7, 1, 0F);
                f.villager.getOffers().add(dual);
                helper.assertTrue(f.menu.getOffers().getLast() == dual, "Different payments or totals above 99 stay separate");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "ranged_027")
    public static void nativeFarmerOfferPreviewAndSerializationRetainAllEighteenCookies(GameTestHelper helper) {
        try (Fixture fixture = new Fixture(helper, 6)) {
            helper.assertValueEqual(fixture.offer.getCostA().getCount(), 3, "The pinned vanilla farmer offer keeps its actual three-emerald price");
            helper.assertValueEqual(fixture.offer.getResult().getCount(), 18, "The pinned vanilla farmer offer produces eighteen cookies");
            helper.assertValueEqual(fixture.menu.getSlot(2).getItem().getCount(), 18, "Only the merchant result preview preserves the full trade batch");
            helper.assertValueEqual(fixture.menu.getSlot(2).getItem().getMaxStackSize(), 16, "Cookie inventory stacks still obey the source sixteen-item cap");
            var ops = helper.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
            MerchantOffer decoded = MerchantOffer.CODEC.parse(ops, MerchantOffer.CODEC.encodeStart(ops, fixture.offer).getOrThrow()).getOrThrow();
            helper.assertValueEqual(decoded.getResult().getCount(), 18, "Merchant offer persistence preserves the complete result");
            RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
            try {
                MerchantOffer.STREAM_CODEC.encode(buffer, fixture.offer);
                MerchantOffer received = MerchantOffer.STREAM_CODEC.decode(buffer);
                helper.assertValueEqual(received.getResult().getCount(), 18, "Server/client offer synchronization preserves the complete result");
                helper.assertValueEqual(received.getCostA().getCount(), 3, "The native network price is unchanged");
            } finally { buffer.release(); }
        }
        helper.succeed();
    }

    @GameTest(template = "ranged_027")
    public static void leftRightHotbarOffhandAndThrowTakeOneFullTradeAndChargeExactlyOnce(GameTestHelper helper) {
        record Action(ClickType type, int button) {}
        for (Action action : List.of(new Action(ClickType.PICKUP, 0), new Action(ClickType.PICKUP, 1),
                new Action(ClickType.SWAP, 0), new Action(ClickType.SWAP, 40), new Action(ClickType.THROW, 0), new Action(ClickType.THROW, 1)))
                try (Fixture fixture = new Fixture(helper, 9)) {
            fixture.menu.clicked(2, action.button(), action.type(), fixture.player);
            fixture.assertTrades(1, 6);
            fixture.assertOutput(18);
            if (action.type() == ClickType.PICKUP) helper.assertValueEqual(fixture.menu.getCarried().getCount(), action.button() == 0 ? 16 : 1,
                    "A trade cursor receives only its legal selected first portion");
            if (action.type() == ClickType.SWAP) helper.assertValueEqual(fixture.player.getInventory().getItem(action.button()).getCount(), 16,
                    "A hotbar/offhand swap stores one legal first stack");
            if (action.type() == ClickType.THROW) helper.assertTrue(fixture.menu.getCarried().isEmpty(), "Throwing the complete offer does not populate the cursor");
            helper.assertValueEqual(fixture.menu.getSlot(2).getItem().getCount(), 18, "Remaining payment permits a complete next offer preview");
        }
        helper.succeed();
    }

    @GameTest(template = "ranged_027")
    public static void directShiftTakesOneTradeAndNativeShiftLoopPaysForEachFurtherCompleteBatch(GameTestHelper helper) {
        try (Fixture fixture = new Fixture(helper, 9)) {
            ItemStack result = fixture.menu.quickMoveStack(fixture.player, 2);
            helper.assertValueEqual(result.getCount(), 18, "A direct quickMoveStack caller receives the full one-transaction marker");
            fixture.assertTrades(1, 6); fixture.assertOutput(18);
            fixture.menu.clicked(2, 0, ClickType.QUICK_MOVE, fixture.player);
            fixture.assertTrades(3, 0); fixture.assertOutput(54);
            helper.assertTrue(fixture.menu.getSlot(2).getItem().isEmpty(), "The native Shift loop stops when the existing payment is exhausted");
        }
        helper.succeed();
    }

    @GameTest(template = "ranged_027")
    public static void fullInventoriesPreserveCursorOffhandAndOverflowInSurvivalAndCreative(GameTestHelper helper) {
        for (GameType mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) for (boolean offhand : List.of(false, true))
                try (Fixture fixture = new Fixture(helper, 6)) {
            fixture.player.setGameMode(mode); fixture.fill(false);
            fixture.menu.clicked(2, offhand ? 40 : 0, offhand ? ClickType.SWAP : ClickType.PICKUP, fixture.player);
            fixture.assertTrades(1, 3); fixture.assertOutput(18);
            helper.assertValueEqual(fixture.droppedCookies(), 2, "A full backpack drops only the two cookies beyond the legal first cursor/offhand stack");
        }
        helper.succeed();
    }

    @GameTest(template = "ranged_027")
    public static void partialShiftWithOneFreeSlotPreservesOverflowAndStopsBeforeChargingBlockedNextOffer(GameTestHelper helper) {
        for (GameType mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) try (Fixture fixture = new Fixture(helper, 9)) {
            fixture.player.setGameMode(mode); fixture.fill(true);
            fixture.menu.clicked(2, 0, ClickType.QUICK_MOVE, fixture.player);
            fixture.assertTrades(1, 6); fixture.assertOutput(18);
            helper.assertValueEqual(fixture.player.getInventory().countItem(Items.COOKIE), 16, "The only free slot stores a legal full cookie stack");
            helper.assertValueEqual(fixture.droppedCookies(), 2, "The remainder is preserved without paying for another blocked offer");
        }
        helper.succeed();
    }

    @GameTest(template = "ranged_027")
    public static void blockedCursorHotbarAndShiftLeavePaymentOfferUsesAndExperienceUntouched(GameTestHelper helper) {
        try (Fixture fixture = new Fixture(helper, 6)) {
            fixture.fill(false);
            fixture.menu.clicked(2, 0, ClickType.QUICK_MOVE, fixture.player);
            fixture.assertTrades(0, 6); fixture.assertOutput(0);
            fixture.menu.clicked(2, 0, ClickType.SWAP, fixture.player);
            fixture.assertTrades(0, 6); fixture.assertOutput(0);
            fixture.menu.setCarried(new ItemStack(Items.IRON_SWORD));
            for (ClickType click : List.of(ClickType.PICKUP, ClickType.THROW)) {
                fixture.menu.clicked(2, 0, click, fixture.player);
                fixture.assertTrades(0, 6); fixture.assertOutput(0);
                helper.assertTrue(fixture.menu.getCarried().is(Items.IRON_SWORD), "An incompatible occupied cursor cannot be replaced or discarded by a trade");
            }
            fixture.menu.setCarried(new ItemStack(Items.COOKIE, 16));
            fixture.menu.clicked(2, 0, ClickType.PICKUP, fixture.player);
            fixture.assertTrades(0, 6); fixture.assertOutput(16);
        }
        try (Fixture fixture = new Fixture(helper, 2)) {
            helper.assertTrue(fixture.menu.getSlot(2).getItem().isEmpty(), "Two emeralds cannot preview a three-emerald trade");
            fixture.menu.clicked(2, 0, ClickType.PICKUP, fixture.player);
            fixture.assertTrades(0, 2); fixture.assertOutput(0);
        }
        helper.succeed();
    }

    @GameTest(template = "ranged_027")
    public static void onlyPaymentSlotsAndVerifiedResultsCanExceedCarriedLimits(GameTestHelper helper) {
        try (Fixture fixture = new Fixture(helper, 6)) {
            fixture.container.setItem(1, new ItemStack(Items.COOKIE, 64));
            helper.assertValueEqual(fixture.container.getItem(1).getCount(), 64, "Secondary payments allow multiple carried stacks");
            fixture.container.setItem(2, new ItemStack(Items.STONE, 9));
            helper.assertValueEqual(fixture.container.getItem(2).getCount(), 4, "A manually supplied result that does not match an active offer is not a batch exemption");
            fixture.container.setItem(0, new ItemStack(Items.EMERALD, 64));
            helper.assertValueEqual(fixture.container.getItem(0).getCount(), 64, "Primary payments allow multiple carried stacks");
            helper.assertValueEqual(fixture.container.getItem(0).getMaxStackSize(), 32, "The emerald item itself is unchanged");
        }
        helper.succeed();
    }

    @GameTest(template = "ranged_027")
    public static void farmerPricesAndFletcherSecondaryCostsKeepNativeAmounts(GameTestHelper helper) {
        try (Fixture fixture = new Fixture(helper, 6)) {
            MerchantOffer wheat = VillagerTrades.TRADES.get(VillagerProfession.FARMER).get(1)[0].getOffer(fixture.villager, RandomSource.create(30));
            helper.assertTrue(wheat != null && wheat.getBaseCostA().is(Items.WHEAT), "The independent pinned farmer listing buys wheat");
            helper.assertValueEqual(wheat.getBaseCostA().getCount(), 20, "The native authored wheat price remains twenty");
            helper.assertValueEqual(wheat.getCostA().getCount(), 20, "The payable price matches the native offer");
            wheat.setSpecialPriceDiff(-2);
            helper.assertValueEqual(wheat.getCostA().getCount(), 18, "Discounts apply to the full base price");
            MerchantOffer gravel = java.util.Arrays.stream(VillagerTrades.TRADES.get(VillagerProfession.FLETCHER).get(1))
                    .map(listing -> listing.getOffer(fixture.villager, RandomSource.create(30)))
                    .filter(offer -> offer != null && offer.getCostB().is(Items.GRAVEL)).findFirst().orElseThrow();
            helper.assertValueEqual(gravel.getCostB().getCount(), 10, "The pinned secondary gravel price remains ten");
            helper.assertValueEqual(new ItemStack(Items.GRAVEL).getMaxStackSize(), 4, "The source gravel cap is four");
            helper.assertFalse(gravel.satisfiedBy(new ItemStack(Items.EMERALD), new ItemStack(Items.GRAVEL, 4)),
                    "A single four-gravel stack cannot satisfy the ten-gravel secondary price");
            fixture.villager.getOffers().add(gravel);
            fixture.menu.setSelectionHint(1);
            fixture.player.getInventory().setItem(9, new ItemStack(Items.GRAVEL, 4));
            fixture.player.getInventory().setItem(10, new ItemStack(Items.GRAVEL, 4));
            fixture.player.getInventory().setItem(11, new ItemStack(Items.GRAVEL, 2));
            fixture.menu.tryMoveItems(1);
            helper.assertValueEqual(fixture.container.getItem(1).getCount(), 10, "Three gravel stacks combine in the second slot");
            fixture.menu.clicked(2, 0, ClickType.PICKUP, fixture.player);
            helper.assertTrue(ItemStack.matches(fixture.menu.getCarried(), gravel.getResult()), "One verified flint result");
            helper.assertTrue(fixture.container.getItem(1).isEmpty(), "All ten gravel are charged");
            helper.assertValueEqual(fixture.container.getItem(0).getCount(), 5, "One emerald is charged");
        }
        helper.succeed();
    }

    @GameTest(template = "ranged_027")
    public static void manualPaymentCanBeToppedUpAndWithdrawnOnlyInCarriedStacks(GameTestHelper helper) {
        try (Fixture f = new Fixture(helper, 0)) {
            var purchase = new MerchantOffer(new ItemCost(Items.POTATO, 26), new ItemStack(Items.EMERALD), 16, 2, .05F);
            f.villager.getOffers().add(purchase);
            f.menu.setSelectionHint(1);
            for (int count : new int[]{16, 9, 1}) {
                helper.assertTrue(f.menu.getSlot(2).getItem().isEmpty(), "No emerald until all 26 potatoes arrive");
                f.menu.setCarried(new ItemStack(Items.POTATO, count));
                f.menu.clicked(0, 0, ClickType.PICKUP, f.player);
                helper.assertTrue(f.menu.getCarried().isEmpty(), "Each partial payment is accepted");
            }
            helper.assertTrue(f.menu.getSlot(2).getItem().is(Items.EMERALD), "Full manual payment previews one emerald");
            f.menu.clicked(0, 0, ClickType.PICKUP, f.player);
            helper.assertValueEqual(f.menu.getCarried().getCount(), 16, "Only one inventory stack moves to the cursor");
            helper.assertValueEqual(f.container.getItem(0).getCount(), 10, "Excess stays in the payment slot");
            helper.assertTrue(f.menu.getSlot(2).getItem().isEmpty(), "Withdrawing cancels the preview");
            f.menu.clicked(0, 0, ClickType.PICKUP, f.player);
            f.menu.clicked(0, 40, ClickType.SWAP, f.player);
            helper.assertValueEqual(f.player.getInventory().getItem(40).getCount(), 16, "Offhand receives one legal stack");
            helper.assertValueEqual(f.container.getItem(0).getCount(), 10, "Offhand withdrawal preserves change");
            helper.assertValueEqual(purchase.getUses(), 0, "Moving payments never trades");
        }
        helper.succeed();
    }

    @GameTest(template = "ranged_027")
    public static void demandAndShiftTradingChargeTheDisplayedPriceAndReturnChange(GameTestHelper helper) {
        try (Fixture f = new Fixture(helper, 0)) {
            var lemon = MiteFoods.LEMON.get();
            var purchase = java.util.Arrays.stream(VillagerTrades.TRADES.get(VillagerProfession.FARMER).get(1))
                    .map(listing -> listing.getOffer(f.villager, f.villager.getRandom()))
                    .filter(offer -> offer != null && offer.getBaseCostA().is(lemon)).findFirst().orElseThrow();
            purchase.setToOutOfStock();
            purchase.updateDemand();
            purchase.resetUses();
            helper.assertValueEqual(purchase.getCostA().getCount(), 39, "Demand adds 17 to the full base of 22");
            purchase.setSpecialPriceDiff(-10);
            helper.assertValueEqual(purchase.getCostA().getCount(), 29, "Reputation adjusts the demand price");
            f.villager.getOffers().add(purchase);
            f.menu.setSelectionHint(1);
            var inventory = f.player.getInventory();
            for (int i = 9; i < 13; i++) inventory.setItem(i, new ItemStack(lemon, 16));
            f.menu.tryMoveItems(1);
            helper.assertValueEqual(f.container.getItem(0).getCount(), 64, "Autofill collects four stacks of lemons");
            f.menu.clicked(2, 0, ClickType.QUICK_MOVE, f.player);
            helper.assertValueEqual(inventory.countItem(Items.EMERALD), 2, "Two complete trades");
            helper.assertValueEqual(purchase.getUses(), 2, "Two offer uses");
            helper.assertValueEqual(f.container.getItem(0).getCount(), 6, "Each trade costs the displayed 29 lemons");
            f.menu.removed(f.player);
            helper.assertValueEqual(inventory.countItem(lemon), 6, "Closing returns exactly the change");
        }
        helper.succeed();
    }

    @GameTest(template = "ranged_027")
    public static void switchingOffersShiftAndClosingReturnEveryPaymentInLegalStacks(GameTestHelper helper) {
        try (Fixture f = new Fixture(helper, 0)) {
            var inventory = f.player.getInventory();
            inventory.setItem(9, new ItemStack(Items.EMERALD, 3));
            f.container.setItem(0, new ItemStack(Items.STONE, 20));
            f.container.setItem(1, new ItemStack(Items.GRAVEL, 10));
            f.menu.tryMoveItems(0);
            helper.assertValueEqual(inventory.countItem(Items.STONE), 20, "Changing offers returns all five stone stacks");
            helper.assertValueEqual(inventory.countItem(Items.GRAVEL), 10, "Changing offers also clears the second payment");
            helper.assertValueEqual(f.container.getItem(0).getCount(), 3, "Selection fills the new payment");
            f.container.setItem(1, new ItemStack(Items.WHITE_WOOL, 18));
            f.menu.clicked(1, 0, ClickType.QUICK_MOVE, f.player);
            helper.assertValueEqual(inventory.countItem(Items.WHITE_WOOL), 18, "Shift returns the full secondary payment");
            f.container.setItem(1, new ItemStack(Items.CARROT, 45));
            f.menu.removed(f.player);
            helper.assertValueEqual(inventory.countItem(Items.CARROT), 45, "Closing returns all remaining carrots");
            helper.assertValueEqual(inventory.countItem(Items.EMERALD), 3, "Closing returns all remaining emeralds");
            for (var stack : inventory.items)
                helper.assertTrue(stack.getCount() <= stack.getMaxStackSize(), "Every returned inventory stack is legal");
        }
        helper.succeed();
    }

    @GameTest(template = "ranged_027")
    public static void fullInventoryAndThrowSplitExcessPaymentsWithoutLoss(GameTestHelper helper) {
        for (boolean close : new boolean[]{false, true}) try (Fixture f = new Fixture(helper, 0)) {
            f.fill(false);
            f.container.setItem(0, new ItemStack(Items.COOKIE, 55));
            f.menu.clicked(0, 0, ClickType.QUICK_MOVE, f.player);
            helper.assertValueEqual(f.container.getItem(0).getCount(), 55, "Blocked shift leaves payment intact");
            if (close) f.menu.removed(f.player);
            else f.menu.clicked(0, 1, ClickType.THROW, f.player);
            f.assertOutput(55);
            helper.assertTrue(f.container.getItem(0).isEmpty(), "The returned payment is no longer in the menu");
        }
        helper.succeed();
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        final ServerPlayer player;
        final EmbeddedChannel channel;
        final Villager villager;
        final MerchantOffer offer;
        final MerchantMenu menu;
        final MerchantContainer container;
        final AtomicInteger events = new AtomicInteger();
        final Consumer<TradeWithVillagerEvent> listener;
        final int startingTradeStat;
        final int startingCraftStat;
        final int startingMerchantXp;

        Fixture(GameTestHelper helper, int emeralds) {
            this.helper = helper;
            var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "mite-trade-stack"), false);
            player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), cookie.gameProfile(), cookie.clientInformation());
            Connection connection = new Connection(PacketFlow.SERVERBOUND); channel = new EmbeddedChannel(connection);
            player.server.getPlayerList().placeNewPlayer(connection, player, cookie);
            player.setGameMode(GameType.SURVIVAL); player.moveTo(helper.absolutePos(new BlockPos(2, 3, 2)).getCenter());
            player.setNoGravity(true); player.setOnGround(true); player.getInventory().clearContent(); PlayerExperience.setTotal(player, 0);
            villager = new Villager(EntityType.VILLAGER, helper.getLevel());
            villager.setNoAi(true); villager.setNoGravity(true); villager.moveTo(player.position().add(1, 0, 0));
            villager.setVillagerData(villager.getVillagerData().setProfession(VillagerProfession.FARMER).setLevel(3));
            helper.getLevel().addFreshEntity(villager);
            // Complete native/source stock initialization before this fixture replaces the entire list
            // with its one authored three-emerald quote. Otherwise getOffers legitimately appends
            // unrelated one-emerald source trades, which the native matcher may preview for two emeralds.
            villager.getOffers();
            offer = java.util.Arrays.stream(VillagerTrades.TRADES.get(VillagerProfession.FARMER).get(3))
                    .map(listing -> listing.getOffer(villager, RandomSource.create(30)))
                    .filter(value -> value != null && value.getResult().is(Items.COOKIE)).findFirst().orElseThrow();
            MerchantOffers offers = new MerchantOffers(); offers.add(offer); villager.setOffers(offers); villager.setTradingPlayer(player);
            villager.overrideXp(0); startingMerchantXp = villager.getVillagerXp();
            menu = new MerchantMenu(89, player.getInventory(), villager); player.containerMenu = menu;
            container = (MerchantContainer) menu.getSlot(0).container;
            startingTradeStat = player.getStats().getValue(Stats.CUSTOM.get(Stats.TRADED_WITH_VILLAGER));
            startingCraftStat = player.getStats().getValue(Stats.ITEM_CRAFTED.get(Items.COOKIE));
            listener = event -> { if (event.getEntity() == player && event.getAbstractVillager() == villager) events.incrementAndGet(); };
            NeoForge.EVENT_BUS.addListener(listener);
            container.setItem(0, new ItemStack(Items.EMERALD, emeralds));
        }

        void assertTrades(int count, int remainingEmeralds) {
            helper.assertValueEqual(container.getItem(0).getCount(), remainingEmeralds, "Each completed offer charges three emeralds exactly once");
            helper.assertValueEqual(offer.getUses(), count, "Each completed offer consumes exactly one use");
            helper.assertValueEqual(player.getStats().getValue(Stats.CUSTOM.get(Stats.TRADED_WITH_VILLAGER)) - startingTradeStat, count,
                    "Each completed offer awards exactly one native trade statistic");
            helper.assertValueEqual(player.getStats().getValue(Stats.ITEM_CRAFTED.get(Items.COOKIE)) - startingCraftStat, count * 18,
                    "The native item statistic records every cookie in every paid batch");
            helper.assertValueEqual(villager.getVillagerXp() - startingMerchantXp, count * offer.getXp(),
                    "Merchant experience is awarded once per completed offer");
            helper.assertValueEqual(events.get(), count, "The native NeoForge trade event is retained once per completed offer");
        }

        void fill(boolean leaveLastFree) {
            for (int slot = 0; slot < player.getInventory().items.size(); slot++)
                player.getInventory().setItem(slot, leaveLastFree && slot == 35 ? ItemStack.EMPTY : new ItemStack(Items.IRON_SWORD));
        }

        int droppedCookies() {
            return helper.getLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(3), entity -> entity.getItem().is(Items.COOKIE))
                    .stream().mapToInt(entity -> entity.getItem().getCount()).sum();
        }

        void assertOutput(int expected) {
            int total = player.getInventory().countItem(Items.COOKIE);
            for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                ItemStack stack = player.getInventory().getItem(slot);
                if (stack.is(Items.COOKIE)) helper.assertTrue(stack.getCount() <= 16, "Every inventory/offhand output stack fits the source cookie cap");
            }
            ItemStack carried = menu.getCarried();
            if (carried.is(Items.COOKIE)) { total += carried.getCount(); helper.assertTrue(carried.getCount() <= 16, "The trade cursor fits the source cookie cap"); }
            for (ItemEntity drop : helper.getLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(3), entity -> entity.getItem().is(Items.COOKIE))) {
                total += drop.getItem().getCount(); helper.assertTrue(drop.getItem().getCount() <= 16, "Every overflow/throw entity fits the source cookie cap");
            }
            helper.assertValueEqual(total, expected, "All paid trade output is conserved across inventory, cursor, offhand and ground");
        }

        @Override public void close() {
            try {
                NeoForge.EVENT_BUS.unregister(listener); menu.setCarried(ItemStack.EMPTY); container.clearContent(); player.getInventory().clearContent();
                helper.getLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(3), entity -> entity.getItem().is(Items.COOKIE)).forEach(ItemEntity::discard);
                villager.setTradingPlayer(null); villager.discard(); player.containerMenu = player.inventoryMenu; player.server.getPlayerList().remove(player);
            } finally { channel.finishAndReleaseAll(); }
        }
    }
}
