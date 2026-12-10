package io.github.ningmeng123.mite.mixin;

import io.github.ningmeng123.mite.entity.HostileAiRange;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
public abstract class HostileAiRangeMixin {
    @Inject(method = "serverAiStep", at = @At("HEAD"), cancellable = true)
    private void mite$pauseDistantAi(CallbackInfo ci) {
        Mob mob = (Mob)(Object)this;
        if (!HostileAiRange.sleeping(mob)) return;
        mob.setNoActionTime(mob.getNoActionTime() + 1);
        mob.setJumping(false);
        mob.setSpeed(0F);
        mob.setXxa(0F);
        mob.setYya(0F);
        mob.setZza(0F);
        ci.cancel();
    }
}
