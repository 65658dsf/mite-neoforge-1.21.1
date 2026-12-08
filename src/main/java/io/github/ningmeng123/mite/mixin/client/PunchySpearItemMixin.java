package io.github.ningmeng123.mite.mixin.client;

import io.github.ningmeng123.mite.item.SpearItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Give both the first-person hand and its item transform back to the spear renderer. @author NingMeng123 */
@Pseudo
@Mixin(targets = "punchy.config.PunchyConfig", remap = false)
public abstract class PunchySpearItemMixin {
    @Inject(method = "isItemBlacklisted", at = @At("HEAD"), cancellable = true)
    private static void mite$nativeSpearPose(ItemStack stack, CallbackInfoReturnable<Boolean> result) {
        if (stack != null && stack.getItem() instanceof SpearItem) result.setReturnValue(true);
    }
}
