package io.github.ningmeng123.mite.mixin.client;

import io.github.ningmeng123.mite.client.LoginTerrainClient;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Rendering and packet handling continue while local player physics is suspended. @author NingMeng123 */
@Mixin(LocalPlayer.class)
public abstract class LoginTerrainPlayerMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void mite$waitForLanding(CallbackInfo ci) {
        if (LoginTerrainClient.waiting((LocalPlayer)(Object)this)) ci.cancel();
    }
}
