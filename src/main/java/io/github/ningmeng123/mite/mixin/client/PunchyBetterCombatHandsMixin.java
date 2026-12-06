package io.github.ningmeng123.mite.mixin.client;

import io.github.ningmeng123.mite.client.BetterCombatPlayerAnimationState;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Yield both Punchy hands for the lifetime of the local player's actual attack layer. @author NingMeng123 */
@Pseudo
@Mixin(targets = "punchy.config.PunchyConfig", remap = false)
public abstract class PunchyBetterCombatHandsMixin {
    @Inject(method = "isHandBlacklisted", at = @At("HEAD"), cancellable = true)
    private static void mite$yieldAttackingHands(Player player, InteractionHand hand, CallbackInfoReturnable<Boolean> callback) {
        if (player instanceof LocalPlayer && BetterCombatPlayerAnimationState.active(player)) {
            callback.setReturnValue(true);
        }
    }
}
