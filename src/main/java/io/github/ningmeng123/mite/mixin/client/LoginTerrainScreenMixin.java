package io.github.ningmeng123.mite.mixin.client;

import io.github.ningmeng123.mite.client.LoginTerrainClient;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The vanilla thirty-second screen timeout is too early on a slow connection. @author NingMeng123 */
@Mixin(ReceivingLevelScreen.class)
public abstract class LoginTerrainScreenMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void mite$waitForRenderedLanding(CallbackInfo ci) {
        if (LoginTerrainClient.holdTerrainScreen()) ci.cancel();
    }
}
