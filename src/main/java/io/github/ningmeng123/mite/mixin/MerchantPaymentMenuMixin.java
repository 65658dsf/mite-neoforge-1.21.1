package io.github.ningmeng123.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.ningmeng123.mite.crafting.MerchantPayments;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Automatic payment, changing the selected trade and closing the menu. @author NingMeng123 */
@Mixin(MerchantMenu.class)
public abstract class MerchantPaymentMenuMixin {
    @WrapOperation(method = "tryMoveItems", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/MerchantMenu;moveItemStackTo(Lnet/minecraft/world/item/ItemStack;IIZ)Z"))
    private boolean mite$returnAllPaymentStacks(MerchantMenu menu, ItemStack stack, int start, int end, boolean reverse,
            Operation<Boolean> original) {
        // One native pass fills at most one empty inventory slot.
        int before = stack.getCount();
        while (!stack.isEmpty()) {
            int remaining = stack.getCount();
            if (!original.call(menu, stack, start, end, reverse) || stack.getCount() >= remaining) break;
        }
        return stack.getCount() < before;
    }

    @Inject(method = "tryMoveItems", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/MerchantMenu;moveFromInventoryToPaymentSlot(ILnet/minecraft/world/item/trading/ItemCost;)V"),
            cancellable = true)
    private void mite$fillBothPayments(int index, CallbackInfo ci, @Local MerchantOffer offer) {
        MerchantMenu menu = (MerchantMenu) (Object) this;
        var first = offer.getItemCostA();
        var second = offer.getItemCostB();
        // Saved offers can ask for the same item twice. Reserve the second slot's share.
        int firstLimit = second.isPresent() && second.get().test(first.itemStack())
                ? offer.getCostA().getCount() : MerchantPayments.priceLimit(first, first.itemStack().getMaxStackSize());
        MerchantPayments.fill(menu, 0, first, firstLimit);
        second.ifPresent(cost -> MerchantPayments.fill(menu, 1, cost,
                MerchantPayments.priceLimit(cost, cost.itemStack().getMaxStackSize())));
        ci.cancel();
    }

    @Inject(method = "removed", at = @At("HEAD"))
    private void mite$returnLegalPaymentStacks(Player player, CallbackInfo ci) {
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        MerchantMenu menu = (MerchantMenu) (Object) this;
        for (int i = 0; i < 2; i++) MerchantPayments.returnExcess(serverPlayer, menu.getSlot(i).getItem());
    }
}
