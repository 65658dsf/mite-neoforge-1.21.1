package io.github.ningmeng123.mite.mixin;

import io.github.ningmeng123.mite.entity.SourceMonsterTargeting;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zoglin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps an active player target during native retaliation. @author NingMeng123 */
@Mixin(Zoglin.class)
public abstract class ZoglinPlayerTargetMixin {
    @Inject(method = "setAttackTarget", at = @At("HEAD"), cancellable = true)
    private void mite$keepPlayerTarget(LivingEntity target, CallbackInfo ci) {
        if (SourceMonsterTargeting.displacesPlayer((Zoglin)(Object)this, target)) ci.cancel();
    }
}
