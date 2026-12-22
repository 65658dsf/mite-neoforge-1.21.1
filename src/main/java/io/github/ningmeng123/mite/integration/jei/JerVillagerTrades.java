package io.github.ningmeng123.mite.integration.jei;

import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.api.MiteExtensions;
import io.github.ningmeng123.mite.crafting.MerchantPayments;
import io.github.ningmeng123.mite.crafting.SourceVillagerTrades;
import io.github.ningmeng123.mite.crafting.VillagerBookTrades;
import io.github.ningmeng123.mite.enchantment.ConfiguredEnchantments;
import io.github.ningmeng123.mite.item.RemovedDiamondEquipment;
import io.github.ningmeng123.mite.rules.SourceVillagerTradeRules;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import jeresources.entry.AbstractVillagerEntry;
import jeresources.entry.VillagerEntry;
import jeresources.jei.JEIConfig;
import jeresources.registry.VillagerRegistry;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

/** Keep native offers alongside the per-rank MITE pools. Never generate or change real villagers' stock. @author NingMeng123 */
final class JerVillagerTrades {
    private final VillagerEntry single, dual;
    private final LinkedHashMap<Stock, StockPage> randomStock = new LinkedHashMap<>();

    private static Int2ObjectOpenHashMap<VillagerTrades.ItemListing[]> emptyRanks() {
        var ranks = new Int2ObjectOpenHashMap<VillagerTrades.ItemListing[]>();
        for (int rank = 1; rank <= 5; rank++) ranks.put(rank, new VillagerTrades.ItemListing[0]);
        return ranks;
    }

    private JerVillagerTrades(VillagerProfession profession) {
        // TradeList drops empty secondary costs when cycling. Separate pages keep all three columns aligned.
        single = new VillagerEntry(profession, emptyRanks());
        dual = new VillagerEntry(profession, emptyRanks());
    }

    static void register(MiteJerCompat compat) {
        var previous = new ArrayList<AbstractVillagerEntry>();
        var pages = new ArrayList<AbstractVillagerEntry>();
        for (var profession : BuiltInRegistries.VILLAGER_PROFESSION) {
            var key = BuiltInRegistries.VILLAGER_PROFESSION.getKey(profession);
            if (!key.getNamespace().equals("minecraft")) continue;
            var existing = VillagerRegistry.getInstance().getVillagers().stream()
                    .filter(v -> v instanceof VillagerEntry entry && entry.getProfession() == profession).toList();
            var pool = SourceVillagerTradeRules.listings(key.getPath());
            if (existing.isEmpty() && pool.isEmpty()) continue;
            try {
                var trades = new JerVillagerTrades(profession);
                for (var entry : existing) trades.nativeStock((VillagerEntry) entry);
                if (!pool.isEmpty()) trades.sourceStock(key.getPath(), pool);
                for (var page : List.of(trades.single, trades.dual))
                    if (!page.getPossibleLevels(null).isEmpty()) pages.add(page);
                pages.addAll(trades.randomStock.values());
                previous.addAll(existing);
            } catch (RuntimeException ex) {
                Mite.LOGGER.warn("Keeping JER's native trades for {}", key, ex);
            }
        }
        compat.replace(JEIConfig.VILLAGER_TYPE, previous, pages);
    }

    private void nativeStock(VillagerEntry entry) {
        for (int level = 0; level < entry.getMaxLevel(); level++) {
            for (var trade : entry.getVillagerTrades(level)) {
                var first = trade.getMinCostA();
                var second = trade.getMinCostB();
                var result = trade.getMinResult();
                if (!allowed(first, second, result)) continue;
                int rank = result.is(Items.ENCHANTED_BOOK) ? Math.max(level + 1, VillagerBookTrades.MINIMUM_LEVEL) : level + 1;
                if (second.isEmpty() && result.is(Items.EMERALD)) {
                    var offers = new MerchantOffers();
                    offers.add(new MerchantOffer(new ItemCost(first.getItem(), first.getCount()), result, 1, 0, 0));
                    MiteExtensions.policy().resourcePreviews().adjustTrades(offers);
                    if (!ItemStack.matches(offers.getFirst().getResult(), result)) {
                        add(single, rank - 1, offers.getFirst());
                        continue;
                    }
                }
                (second.isEmpty() ? single : dual).getVillagerTrades(rank - 1).add(trade);
            }
        }
    }

    private void sourceStock(String profession, List<SourceVillagerTradeRules.Listing> pool) {
        var villager = single.getVillagerEntity();
        var random = RandomSource.create(196L);
        var offers = new MerchantOffers();
        boolean sellsBooks = single.getProfession() == VillagerProfession.CLERIC;
        for (var listing : pool) {
            if (listing.kind() == SourceVillagerTradeRules.Kind.BOOK) sellsBooks = true;
            else offers.add(SourceVillagerTrades.create(villager, listing, random));
        }
        if (sellsBooks) {
            for (var definition : SourceVillagerTrades.enabledBookEnchantments())
                offers.add(SourceVillagerTrades.book(villager, definition, random));
        }
        offers.add(SourceVillagerTrades.create(villager, SourceVillagerTrades.fallback(profession), random));
        var addon = MiteExtensions.policy().resourcePreviews();
        addon.adjustTrades(offers);
        addon.additionalTrades(villager, offers::add);
        MerchantPayments.combineEmeraldPrices(offers);
        for (var offer : offers) {
            if (!allowed(offer.getBaseCostA(), offer.getCostB(), offer.getResult())) continue;
            int first = offer.getResult().is(Items.ENCHANTED_BOOK) ? VillagerBookTrades.MINIMUM_LEVEL : 1;
            var stock = new Stock(first, !offer.getCostB().isEmpty());
            var page = randomStock.computeIfAbsent(stock, key -> new StockPage(single.getProfession(), key.minimumRank()));
            if (page.offers.stream().anyMatch(other -> same(offer, other))) continue;
            add(page, page.offers.size() % StockPage.ROWS, offer);
            page.offers.add(offer);
        }
    }

    private record Stock(int minimumRank, boolean secondCost) {}

    /** Any rank after unlocking. Four rows leave room for the translated heading above the first trade. */
    static final class StockPage extends VillagerEntry {
        private static final int ROWS = 4;
        final int minimumRank;
        private final List<MerchantOffer> offers = new ArrayList<>();

        StockPage(VillagerProfession profession, int minimumRank) {
            super(profession, emptyRanks());
            this.minimumRank = minimumRank;
        }
        @Override public boolean hasLevels() { return false; }
        @Override public String getDisplayName() {
            return I18n.get("mite.jer.stock", I18n.get(super.getDisplayName()), minimumRank);
        }
    }

    private static boolean same(MerchantOffer a, MerchantOffer b) {
        return ItemStack.matches(a.getBaseCostA(), b.getBaseCostA()) && ItemStack.matches(a.getCostB(), b.getCostB())
                && ItemStack.matches(a.getResult(), b.getResult());
    }

    private static void add(VillagerEntry page, int row, MerchantOffer offer) {
        page.getVillagerTrades(row).addITradeList(new VillagerTrades.ItemListing[]{(entity, random) -> offer});
    }

    private static boolean allowed(ItemStack first, ItemStack second, ItemStack result) {
        if (first.isEmpty() || result.isEmpty() || RemovedDiamondEquipment.isRemoved(first)
                || RemovedDiamondEquipment.isRemoved(second) || RemovedDiamondEquipment.isRemoved(result)) return false;
        var stored = result.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
        return stored.isEmpty() || stored.keySet().stream().anyMatch(ConfiguredEnchantments::enabled);
    }
}
