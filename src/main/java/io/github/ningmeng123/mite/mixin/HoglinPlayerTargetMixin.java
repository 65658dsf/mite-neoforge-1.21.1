package io.github.ningmeng123.mite.mixin;

import io.github.ningmeng123.mite.entity.SourceMonsterTargeting;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.hoglin.HoglinAi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps an active player target during native retaliation. @author NingMeng123 */
@Mixin(HoglinAi.class)
public abstract class HoglinPlayerTargetMixin {
    @Inject(method = "setAttackTarget", at = @At("HEAD"), cancellable = true)
    private static void mite$keepPlayerTarget(Hoglin hoglin, LivingEntity target, CallbackInfo ci) {
        if (SourceMonsterTargeting.displacesPlayer(hoglin, target)) ci.cancel();
    }
}
