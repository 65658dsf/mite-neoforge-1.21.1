package io.github.ningmeng123.mite.mixin.client;

import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import io.github.ningmeng123.mite.survival.FoodConsumption;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Allow sprinting from the first point of satiation, including at level zero. @author NingMeng123 */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerFoodMixin {
    @Inject(method = "hasEnoughFoodToStartSprinting", at=@At("HEAD"),cancellable=true)
    private void mite$sprintWhileFed(CallbackInfoReturnable<Boolean> cir) {
        LocalPlayer player=(LocalPlayer)(Object)this;
        // This eligibility method is also polled during ordinary forward walking. The shared
        // LivingEntity sprint-toggle hook rejects and reveals a curse only on an actual attempt.
        cir.setReturnValue(!FoodConsumption.needsFoodForAction(player));
    }
}
