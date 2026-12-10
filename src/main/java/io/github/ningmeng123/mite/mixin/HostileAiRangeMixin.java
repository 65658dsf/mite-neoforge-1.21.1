package io.github.ningmeng123.mite.mixin;

import io.github.ningmeng123.mite.entity.HostileAiRange;
import io.github.ningmeng123.mite.entity.DistantPursuit;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.JumpControl;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
public abstract class HostileAiRangeMixin implements DistantPursuit.Access {
    @Shadow protected PathNavigation navigation;
    @Shadow protected MoveControl moveControl;
    @Shadow protected JumpControl jumpControl;
    @Unique private DistantPursuit mite$distantPursuit;
    @Override public boolean mite$distantNavigation() { return mite$distantPursuit != null; }

    @Inject(method = "serverAiStep", at = @At("TAIL"))
    private void mite$acquireVisiblePlayerInCube(CallbackInfo ci) {
        if (mite$distantPursuit == null) HostileAiRange.acquireInCube((Mob)(Object)this);
    }

    @Inject(method = "serverAiStep", at = @At("HEAD"), cancellable = true)
    private void mite$pauseDistantAi(CallbackInfo ci) {
        Mob mob = (Mob)(Object)this;
        if (!HostileAiRange.sleeping(mob)) {
            mite$distantPursuit = null;
            return;
        }
        if (mite$distantPursuit == null || !mite$distantPursuit.usesNavigationOf(mob)) mite$distantPursuit = new DistantPursuit(mob);
        mob.setNoActionTime(mob.getNoActionTime() + 1);
        mite$distantPursuit.tick(mob);
        // Use native fields: a mounted mob's public accessors can point to its vehicle.
        if (mite$distantPursuit.tickFlight(mob)) {
            ci.cancel();
            return;
        }
        if (!navigation.isDone()) {
            navigation.tick();
            moveControl.tick();
            jumpControl.tick();
        } else {
            mob.setJumping(false);
            mob.setSpeed(0F);
            mob.setXxa(0F);
            mob.setYya(0F);
            mob.setZza(0F);
        }
        ci.cancel();
    }
}
