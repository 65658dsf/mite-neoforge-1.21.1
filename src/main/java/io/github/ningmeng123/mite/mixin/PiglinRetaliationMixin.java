package io.github.ningmeng123.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.ningmeng123.mite.entity.PiglinRetaliation;
import io.github.ningmeng123.mite.entity.SourceMonsterTargeting;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.sensing.Sensor;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Preserves retaliation and help calls without exempting ordinary hoglin hunts. @author NingMeng123 */
@Mixin(PiglinAi.class)
public abstract class PiglinRetaliationMixin {
    @Inject(method = "isNearestValidAttackTarget", at = @At("RETURN"), cancellable = true)
    private static void mite$keepEligiblePlayer(Piglin mob, LivingEntity target, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() || SourceMonsterTargeting.lockedPlayer(mob) != target) return;
        boolean angry = mob.getBrain().isMemoryValue(MemoryModuleType.ANGRY_AT, target.getUUID());
        if (angry ? Sensor.isEntityAttackableIgnoringLineOfSight(mob, target)
                : (!PiglinAi.isWearingGold(target) || mob.getBrain().hasMemoryValue(MemoryModuleType.UNIVERSAL_ANGER))
                        && Sensor.isEntityAttackable(mob, target)) cir.setReturnValue(true);
    }

    @WrapMethod(method = "wasHurtBy")
    private static void mite$hurtRetaliation(Piglin piglin, LivingEntity attacker, Operation<Void> original) {
        PiglinRetaliation.begin();
        try { original.call(piglin, attacker); }
        finally { PiglinRetaliation.end(); }
    }

    @WrapMethod(method = "maybeRetaliate")
    private static void mite$groupRetaliation(AbstractPiglin piglin, LivingEntity attacker, Operation<Void> original) {
        PiglinRetaliation.begin();
        try { original.call(piglin, attacker); }
        finally { PiglinRetaliation.end(); }
    }

    @Inject(method = "setAngerTarget", at = @At("HEAD"), cancellable = true)
    private static void mite$keepAngerAtCurrentPlayer(AbstractPiglin piglin, LivingEntity target, CallbackInfo ci) {
        if (SourceMonsterTargeting.displacesPlayer(piglin, target)) ci.cancel();
    }

    @Inject(method = "setAngerTarget", at = @At("RETURN"))
    private static void mite$rememberRetaliation(AbstractPiglin piglin, LivingEntity target, CallbackInfo ci) {
        PiglinRetaliation.angerTargetSet(piglin, target);
    }
}
