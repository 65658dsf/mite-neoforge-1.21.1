package io.github.ningmeng123.mite.crafting;

import io.github.ningmeng123.mite.registry.MiteItemStacking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;

/** Keep full payments inside the merchant menu and normal stacks everywhere else. @author NingMeng123 */
public final class MerchantPayments {
    private MerchantPayments() {}

    public static int priceLimit(ItemCost cost, int carriedLimit) {
        int limit = carriedLimit;
        if (carriedLimit > 1 && (MiteItemStacking.limit(cost.itemStack()) > 0 || cost.count() > carriedLimit))
            limit = Math.max(limit, Item.DEFAULT_MAX_STACK_SIZE);
        return Math.max(limit, cost.count());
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
