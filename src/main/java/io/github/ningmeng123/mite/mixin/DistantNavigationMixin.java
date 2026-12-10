package io.github.ningmeng123.mite.mixin;

import io.github.ningmeng123.mite.entity.DistantPursuit;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Block changes must not start extra searches between distant pursuit pulses. @author NingMeng123 */
@Mixin(PathNavigation.class)
public abstract class DistantNavigationMixin {
    @Shadow @Final protected Mob mob;
    @Shadow protected boolean hasDelayedRecomputation;

    @Inject(method = "recomputePath", at = @At("HEAD"), cancellable = true)
    private void mite$deferDistantRecompute(CallbackInfo ci) {
        if (((DistantPursuit.Access)mob).mite$distantNavigation()) {
            hasDelayedRecomputation = false;
            ci.cancel();
        }
    }
}
