package io.github.ningmeng123.mite.api;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

/** Addon rewards that cannot be discovered from loot tables. No client or optional mod types. @author NingMeng123 */
public interface ResourcePreviews {
    ResourcePreviews NONE = new ResourcePreviews() {};

    record Drop(Item item, int min, int max, float chance, boolean playerKill, String... conditions) {}
    record RewardPool(String name, List<Drop> drops) {}

    default void mobDrops(Mob mob, Consumer<Drop> output) {}
    default boolean replacesPlayerDrop(Mob mob, Item item) { return false; }
    default List<RewardPool> rewardPools() { return List.of(); }
    default void fishingDrops(Consumer<Drop> output) {}
    default void cropDrops(Consumer<Drop> output) {}
    default void adjustTrades(MerchantOffers offers) {}
    default void additionalTrades(Villager villager, Consumer<MerchantOffer> output) {}
}
