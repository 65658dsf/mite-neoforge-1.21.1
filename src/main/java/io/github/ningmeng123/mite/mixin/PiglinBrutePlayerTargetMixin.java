package io.github.ningmeng123.mite.mixin;

import io.github.ningmeng123.mite.entity.SourceMonsterTargeting;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.sensing.Sensor;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.monster.piglin.PiglinBruteAi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Brutes keep an eligible player when their nearest-player sensor changes. @author NingMeng123 */
@Mixin(PiglinBruteAi.class)
public abstract class PiglinBrutePlayerTargetMixin {
    @Inject(method = "isNearestValidAttackTarget", at = @At("RETURN"), cancellable = true)
    private static void mite$keepEligiblePlayer(AbstractPiglin mob, LivingEntity target, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() || SourceMonsterTargeting.lockedPlayer(mob) != target) return;
        boolean angry = mob.getBrain().isMemoryValue(MemoryModuleType.ANGRY_AT, target.getUUID());
        if (angry ? Sensor.isEntityAttackableIgnoringLineOfSight(mob, target)
                : target.closerThan(mob, 12D) && Sensor.isEntityAttackable(mob, target)) cir.setReturnValue(true);
    }
}
