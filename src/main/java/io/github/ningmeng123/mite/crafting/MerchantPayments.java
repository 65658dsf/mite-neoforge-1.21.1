package io.github.ningmeng123.mite.crafting;

import io.github.ningmeng123.mite.registry.MiteItemStacking;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

/** Keep full payments inside the merchant menu and normal stacks everywhere else. @author NingMeng123 */
public final class MerchantPayments {
    private MerchantPayments() {}

    public static int priceLimit(ItemCost cost, int carriedLimit) {
        int limit = carriedLimit;
        if (carriedLimit > 1 && (MiteItemStacking.limit(cost.itemStack()) > 0 || cost.count() > carriedLimit))
            limit = Math.max(limit, Item.DEFAULT_MAX_STACK_SIZE);
        return Math.max(limit, cost.count());
    }

    /** Older offers and addons split emeralds at the inventory limit, even when one payment slot suffices. */
    public static void combineEmeraldPrices(MerchantOffers offers) {
        for (int i = 0; i < offers.size(); i++) {
            var offer = offers.get(i);
            var second = offer.getItemCostB().orElse(null);
            if (second == null || !second.itemStack().is(Items.EMERALD)) continue;
            var first = offer.getItemCostA();
            if (!first.itemStack().is(Items.EMERALD) || !first.components().equals(second.components())
                    || first.count() > Item.ABSOLUTE_MAX_STACK_SIZE - second.count() || !offer.shouldRewardExp()) continue;
            var total = new ItemCost(first.item(), first.count() + second.count(), first.components());
            offers.set(i, withPayment(offer, total, Optional.empty()));
        }
    }

    /** Public offer constructors always reward experience. Only use this for offers that already do. */
    static MerchantOffer withPayment(MerchantOffer offer, ItemCost first, Optional<ItemCost> second) {
        var updated = new MerchantOffer(first, second, offer.getResult().copy(), offer.getUses(), offer.getMaxUses(),
                offer.getXp(), offer.getPriceMultiplier(), offer.getDemand());
        updated.setSpecialPriceDiff(offer.getSpecialPriceDiff());
        return updated;
    }

    /** Native selection fills from inventory in menu order, merging only identical components. */
    public static void fill(MerchantMenu menu, int index, ItemCost cost, int limit) {
        var payment = menu.getSlot(index);
        for (int i = 3; i < menu.slots.size() && payment.getItem().getCount() < limit; i++) {
            var source = menu.getSlot(i);
            var stack = source.getItem();
            if (stack.isEmpty() || !cost.test(stack)) continue;
            int before = stack.getCount();
            payment.safeInsert(stack, limit - payment.getItem().getCount());
            if (stack.getCount() != before) source.setChanged();
        }
    }

    /** A normal pickup or swap would move the entire payment to a single carried stack. */
    public static boolean withdraw(MerchantMenu menu, Player player, int index, int button, ClickType type) {
        if (index != 0 && index != 1) return false;
        var slot = menu.getSlot(index);
        var stack = slot.getItem();
        int limit = stack.getMaxStackSize();
        if (stack.isEmpty() || stack.getCount() <= limit) return false;
        if (type == ClickType.PICKUP && (button == 0 || button == 1)) {
            if (!menu.getCarried().isEmpty())
                return !ItemStack.isSameItemSameComponents(stack, menu.getCarried());
            int amount = button == 0 ? stack.getCount() : (stack.getCount() + 1) / 2;
            menu.setCarried(slot.safeTake(amount, limit, player));
            return true;
        }
        if (type == ClickType.SWAP && (button >= 0 && button < 9 || button == 40)) {
            if (player.getInventory().getItem(button).isEmpty())
                player.getInventory().setItem(button, slot.safeTake(limit, limit, player));
            return true;
        }
        if (type == ClickType.THROW && button == 1 && menu.getCarried().isEmpty()) {
            ItemStack removed = slot.safeTake(stack.getCount(), Integer.MAX_VALUE, player);
            while (!removed.isEmpty()) player.drop(removed.split(limit), true);
            return true;
        }
        return false;
    }

    /** Leave the final stack to MerchantMenu.removed, including its ordinary disconnect handling. */
    public static void returnExcess(ServerPlayer player, ItemStack payment) {
        while (!payment.isEmpty() && payment.getCount() > payment.getMaxStackSize()) {
            ItemStack part = payment.split(payment.getMaxStackSize());
            if (player.isAlive() && !player.hasDisconnected()) player.getInventory().placeItemBackInInventory(part);
            else player.drop(part, false);
        }
    }
}
