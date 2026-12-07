package io.github.ningmeng123.mite.mixin.client;

import io.github.ningmeng123.mite.client.AcceleratedEntityRenderCompatibility;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Respect the vanilla pipeline for individual texture- and depth-sensitive draws. @author NingMeng123 */
@Pseudo
@Mixin(targets = "com.github.argon4w.acceleratedrendering.features.entities.AcceleratedEntityRenderingFeature", remap = false)
public abstract class AcceleratedEntityPipelineMixin {
    @Inject(method = "shouldUseAcceleratedPipeline()Z", at = @At("HEAD"), cancellable = true, require = 1, remap = false)
    private static void mite$useVanillaPipeline(CallbackInfoReturnable<Boolean> cir) {
        if (AcceleratedEntityRenderCompatibility.useVanillaPipeline()) cir.setReturnValue(false);
    }
}
