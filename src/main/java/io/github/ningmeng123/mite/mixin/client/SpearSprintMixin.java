package io.github.ningmeng123.mite.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.ningmeng123.mite.item.SpearItem;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Keep normal movement input and sprint while bracing a spear. @author NingMeng123 */
@Mixin(LocalPlayer.class)
public abstract class SpearSprintMixin {
    @ModifyExpressionValue(method = {"aiStep", "canStartSprinting"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;isUsingItem()Z"))
    private boolean mite$usingSlowingItem(boolean using) {
        return using && !(((LocalPlayer)(Object)this).getUseItem().getItem() instanceof SpearItem);
    }
}
