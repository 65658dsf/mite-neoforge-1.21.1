package io.github.ningmeng123.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.MerchantContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Payment slots hold full quotes. Only a verified offer may supply an oversized result. @author NingMeng123 */
@Mixin(MerchantContainer.class)
public abstract class MerchantBatchContainerMixin implements Container {
    @Shadow private MerchantOffer activeOffer;

    @Override
    public int getMaxStackSize(ItemStack stack) {
        return getMaxStackSize();
    }

    @WrapOperation(method = "setItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;limitSize(I)V"))
    private void mite$keepFullOfferResult(ItemStack stack, int maximum, Operation<Void> original, int slot, ItemStack incoming) {
        if (slot == 2 && !stack.isEmpty() && stack.getCount() > stack.getMaxStackSize() && activeOffer != null && !activeOffer.isOutOfStock()
                && ItemStack.matches(stack, activeOffer.assemble())) return;
        original.call(stack, slot == 2 ? Math.min(maximum, stack.getMaxStackSize()) : maximum);
    }
}
