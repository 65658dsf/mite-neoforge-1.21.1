package io.github.ningmeng123.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.ningmeng123.mite.crafting.MerchantPayments;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Keep demand and discounts in the native formula used for display, matching and payment. @author NingMeng123 */
@Mixin(MerchantOffer.class)
public abstract class MerchantOfferMixin {
    @ModifyExpressionValue(method = "getModifiedCostCount", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;getMaxStackSize()I"))
    private int mite$tradePriceLimit(int carriedLimit, ItemCost cost) {
        return MerchantPayments.priceLimit(cost, carriedLimit);
    }
}
