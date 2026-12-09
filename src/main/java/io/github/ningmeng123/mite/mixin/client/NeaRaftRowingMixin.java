package io.github.ningmeng123.mite.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.ningmeng123.mite.client.RaftRowingAnimation;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Reserve NEA's ordinary boat animation for boats that use its two-paddle grip. @author NingMeng123 */
@Pseudo
@Mixin(targets = "dev.tr7zw.notenoughanimations.animations.hands.BoatAnimation", remap = false)
public abstract class NeaRaftRowingMixin {
    @ModifyReturnValue(method = "isValid", at = @At("RETURN"), require = 0)
    private boolean mite$useOrdinaryBoatAnimation(boolean valid, AbstractClientPlayer rider) {
        return valid && RaftRowingAnimation.riddenRaft(rider) == null;
    }
}
