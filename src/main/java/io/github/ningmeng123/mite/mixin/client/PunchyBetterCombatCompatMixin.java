package io.github.ningmeng123.mite.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keep Better Combat's display settings and attack layer under its own control. @author NingMeng123 */
@Pseudo
@Mixin(targets = "punchy.compat.BetterCombatCompat", remap = false)
public abstract class PunchyBetterCombatCompatMixin {
    // Punchy's bridge can replace the first-person mode at startup, stop the attack layer
    // on tick, and enqueue a second swing on hit. Its weapon queries are still used elsewhere.
    @Inject(method = {"applyVanillaItemDisplay", "forceStopAttackAnimation", "suppressItemPoses",
            "handleAttackStart", "handleAttackHit"}, at = @At("HEAD"), cancellable = true)
    private static void mite$leaveBetterCombatAnimationAlone(CallbackInfo callback) {
        callback.cancel();
    }
}
