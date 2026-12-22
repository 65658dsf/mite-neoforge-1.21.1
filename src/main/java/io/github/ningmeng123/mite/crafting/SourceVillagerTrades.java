package io.github.ningmeng123.mite.crafting;

import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.api.MiteExtensions;
import io.github.ningmeng123.mite.config.MiteConfig;
import io.github.ningmeng123.mite.enchantment.R196EnchantmentCatalog;
import io.github.ningmeng123.mite.enchantment.R196EnchantmentTable;
import io.github.ningmeng123.mite.integration.VillagerRestockTiming;
import io.github.ningmeng123.mite.rules.SourceVillagerTradeRules;
import io.github.ningmeng123.mite.rules.SourceVillagerTradeRules.Listing;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.Util;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;
import net.neoforged.neoforge.event.entity.player.TradeWithVillagerEvent;

/** Adds source stock to modern professions without replacing native offers or trade transactions. @author NingMeng123 */
@EventBusSubscriber(modid = Mite.MOD_ID)
public final class SourceVillagerTrades {
    public static final String STATE = "mite_source_villager_trades";
    private SourceVillagerTrades() {}

    @SubscribeEvent
    public static void traded(TradeWithVillagerEvent event) {
        if (event.getAbstractVillager() instanceof Villager villager) VillagerRestockTiming.startCycle(villager);
    }

    @SubscribeEvent
    public static void preserveStockOnConversion(LivingConversionEvent.Post event) {
        var from = event.getEntity();
        var to = event.getOutcome();
        if (!(from instanceof Villager && to instanceof ZombieVillager
                || from instanceof ZombieVillager && to instanceof Villager)) return;
        // Vanilla transfers the offers and their uses, but not their generation history or deadline.
        for (String key : List.of(STATE, VillagerRestockTiming.RESTOCK_AT)) {
            var value = from.getPersistentData().get(key);
            if (value != null) to.getPersistentData().put(key, value.copy());
        }
    }

    public static void ensure(Villager villager, MerchantOffers offers) {
        ensureSourceStock(villager,offers);
        if(!villager.level().isClientSide&&!villager.isBaby())MiteExtensions.policy().villagerOffers(villager,offers);
    }

    private static void ensureSourceStock(Villager villager, MerchantOffers offers) {
        if (villager.level().isClientSide || villager.isBaby()) return;
        ResourceLocation professionId = BuiltInRegistries.VILLAGER_PROFESSION.getKey(villager.getVillagerData().getProfession());
        if (professionId == null || !professionId.getNamespace().equals("minecraft")) return;
        List<Listing> pool = SourceVillagerTradeRules.listings(professionId.getPath());
        if (pool.isEmpty()) return;
        CompoundTag state = villager.getPersistentData().getCompound(STATE);
        if (!state.getString("profession").equals(professionId.toString())) {
            state = new CompoundTag();
            state.putString("profession", professionId.toString());
        }
        int level = villager.getVillagerData().getLevel();
        ListTag known = state.getList("known", 8);
        if (!state.getBoolean("full_prices")) {
            if (!known.isEmpty()) restoreSavedPrices(pool, known, offers);
            state.putBoolean("full_prices", true);
        }
        if (state.getInt("level") >= level) return;
        // One source q(1) attempt per modern rank; existing villagers receive their attained ranks once.
        for (int rank=state.getInt("level")+1; rank<=level; rank++) {
            List<Listing> candidates = new ArrayList<>();
            for (Listing listing : pool) if ((listing.kind() != SourceVillagerTradeRules.Kind.BOOK || rank >= VillagerBookTrades.MINIMUM_LEVEL) && villager.getRandom().nextFloat()
                    < SourceVillagerTradeRules.probability(listing.probability(), known.size())) candidates.add(listing);
            if (candidates.isEmpty()) {
                candidates.add(fallback(professionId.getPath()));
            }
            // Uniform selection from the accepted pool is equivalent to source shuffle + first.
            Listing chosen = candidates.get(villager.getRandom().nextInt(candidates.size()));
            StringTag key = StringTag.valueOf(chosen.id());
            if (known.contains(key)) continue;
            MerchantOffer offer = create(villager, chosen, villager.getRandom());
            if (offer != null) { offers.add(offer); known.add(key); }
        }
        state.putInt("level", level);
        state.put("known", known);
        villager.getPersistentData().put(STATE,state);
    }

    /** Repair only recorded source offers whose old costs cannot occur in the full price table. */
    private static void restoreSavedPrices(List<Listing> pool, ListTag known, MerchantOffers offers) {
        for (Listing listing : pool) {
            if (!known.contains(StringTag.valueOf(listing.id()))) continue;
            if (listing.kind() != SourceVillagerTradeRules.Kind.BUY && listing.kind() != SourceVillagerTradeRules.Kind.BOOK) continue;
            Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(listing.item()));
            for (int i = 0; i < offers.size(); i++) {
                MerchantOffer old = offers.get(i);
                if (old.getMaxUses() != 7 || old.getXp() != 1 || old.getPriceMultiplier() != 0F || !old.shouldRewardExp()) continue;
                ItemStack first = old.getBaseCostA(), second = old.getCostB();
                ItemCost payment;
                Optional<ItemCost> extra;
                if (listing.kind() == SourceVillagerTradeRules.Kind.BUY && first.is(item) && second.isEmpty()
                        && first.getCount() == first.getMaxStackSize() && first.getCount() < listing.minimum()
                        && old.getResult().is(Items.EMERALD) && old.getResult().getCount() == 1) {
                    // The old fixed wheat/wool price stored no roll. Use the lowest valid price.
                    payment = new ItemCost(item, listing.minimum());
                    extra = Optional.empty();
                } else if (listing.kind() == SourceVillagerTradeRules.Kind.BOOK && old.getResult().is(item)
                        && first.is(Items.EMERALD) && first.getCount() == 32 && second.is(Items.EMERALD) && second.getCount() <= 32) {
                    payment = new ItemCost(Items.BOOK);
                    extra = Optional.of(new ItemCost(Items.EMERALD, first.getCount() + second.getCount()));
                } else continue;
                var restored = new MerchantOffer(payment, extra, old.getResult().copy(), old.getUses(), old.getMaxUses(),
                        old.getXp(), old.getPriceMultiplier(), old.getDemand());
                restored.setSpecialPriceDiff(old.getSpecialPriceDiff());
                offers.set(i, restored);
                break;
            }
        }
    }

    public static Listing fallback(String profession) {
        return new Listing("fallback_gold",3,profession,SourceVillagerTradeRules.Kind.BUY,"minecraft:gold_ingot",1F,4,8);
    }

    public static MerchantOffer create(Villager villager, Listing listing, RandomSource random) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(listing.item()));
        if (item == Items.AIR) throw new IllegalStateException("Missing source villager item: "+listing.item());
        return switch (listing.kind()) {
            case BUY -> offer(new ItemCost(item, listing.rollCount(random::nextInt)), Optional.empty(), new ItemStack(Items.EMERALD));
            case SELL -> {
                int price = listing.rollCount(random::nextInt);
                yield offer(new ItemCost(Items.EMERALD, price < 0 ? 1 : price), Optional.empty(),
                        new ItemStack(item, price < 0 ? -price : 1));
            }
            case GRAVEL -> offer(new ItemCost(Items.GRAVEL,4),Optional.of(new ItemCost(Items.EMERALD)),
                    new ItemStack(Items.FLINT,SourceVillagerTradeRules.count(4,6,random::nextInt)));
            case BOOK -> {
                if (villager.getVillagerData().getLevel() < VillagerBookTrades.MINIMUM_LEVEL) yield null;
                var definitions = enabledBookEnchantments();
                if (definitions.isEmpty()) yield null;
                yield book(villager, Util.getRandom(definitions, random), random);
            }
            case ENCHANT -> {
                int price = SourceVillagerTradeRules.count(2,5,random::nextInt);
                ItemStack output = new ItemStack(item);
                List<Holder<Enchantment>> allowed = villager.level().registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                        .holders().map(holder -> (Holder<Enchantment>)holder).toList();
                var selected = R196EnchantmentTable.randomEnchantments(output,5+random.nextInt(15),random,allowed);
                var enchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
                for (var entry : selected) enchantments.set(entry.enchantment,entry.level);
                output.set(DataComponents.ENCHANTMENTS,enchantments.toImmutable());
                yield offer(new ItemCost(item),Optional.of(new ItemCost(Items.EMERALD,price)),output);
            }
        };
    }

    public static List<R196EnchantmentCatalog.Definition> enabledBookEnchantments() {
        return R196EnchantmentCatalog.definitions().stream()
                .filter(definition -> MiteConfig.enchantmentEnabled(definition.resourceId())).toList();
    }

    public static void addClericLevelUpBooks(Villager villager, MerchantOffers offers) {
        var data = villager.getVillagerData();
        if (villager.level().isClientSide || villager.isBaby() || data.getProfession() != VillagerProfession.CLERIC
                || data.getLevel() < VillagerBookTrades.MINIMUM_LEVEL) return;

        var definitions = enabledBookEnchantments();
        if (definitions.isEmpty()) return;
        var random = villager.getRandom();
        for (int slot = 0; slot < 2; slot++) {
            if (random.nextBoolean()) offers.add(book(villager, Util.getRandom(definitions, random), random));
        }
    }

    public static MerchantOffer book(Villager villager, R196EnchantmentCatalog.Definition definition, RandomSource random) {
        int level = random.nextInt(definition.maxGeneratedLevel()) + 1;
        int emeralds = 2 + random.nextInt(5 + level * 10) + 3 * level;
        Holder<Enchantment> holder = villager.level().registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                .getHolderOrThrow(net.minecraft.resources.ResourceKey.create(Registries.ENCHANTMENT, ResourceLocation.parse(definition.resourceId())));
        var enchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        enchantments.set(holder, level);
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        book.set(DataComponents.STORED_ENCHANTMENTS, enchantments.toImmutable());
        return offer(new ItemCost(Items.BOOK), Optional.of(new ItemCost(Items.EMERALD, emeralds)), book);
    }

    private static MerchantOffer offer(ItemCost first, Optional<ItemCost> second, ItemStack output) {
        // Source offers start with seven uses and share the villager's restock cycle.
        return new MerchantOffer(first,second,output,7,1,0F);
    }
}
