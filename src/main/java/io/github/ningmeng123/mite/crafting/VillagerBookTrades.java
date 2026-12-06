package io.github.ningmeng123.mite.crafting;

import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.enchantment.ConfiguredEnchantments;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import java.util.ArrayList;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffers;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;

/** All enchanted-book sellers unlock at apprentice, including saved novice stock. @author NingMeng123 */
@EventBusSubscriber(modid = Mite.MOD_ID)
public final class VillagerBookTrades {
    public static final int MINIMUM_LEVEL = 2;
    private VillagerBookTrades() {}

    @SubscribeEvent
    public static void moveNativeBooks(VillagerTradesEvent event) {
        var novice = event.getTrades().get(1);
        if (novice == null) return;
        var books = novice.stream().filter(listing -> listing instanceof VillagerTrades.EnchantBookForEmeralds).toList();
        novice.removeAll(books);
        event.getTrades().computeIfAbsent(MINIMUM_LEVEL, ignored -> new ArrayList<>()).addAll(books);
    }

    public static void restrict(Villager villager, MerchantOffers offers) {
        if (villager.level().isClientSide) return;
        offers.removeIf(offer -> {
            var result = offer.getResult();
            if (!result.is(Items.ENCHANTED_BOOK)) return false;
            if (villager.getVillagerData().getLevel() < MINIMUM_LEVEL) return true;
            var stored = result.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
            return !stored.isEmpty() && stored.keySet().stream().noneMatch(ConfiguredEnchantments::enabled);
        });
    }
}
