package io.github.ningmeng123.mite.entity;

import io.github.ningmeng123.mite.mixin.MobEffectDurationAccessor;
import java.util.List;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Mob;

/** Snapshot before discard clears effects, then give independent instances to the replacement. @author NingMeng123 */
public final class MobConversionEffects {
    private MobConversionEffects() {}

    public static List<MobEffectInstance> capture(Mob mob) {
        return mob.getActiveEffects().stream().filter(effect -> effect.getEffect().value().isBeneficial())
                .map(MobConversionEffects::copy).toList();
    }

    private static MobEffectInstance copy(MobEffectInstance original) {
        MobEffectInstance result = new MobEffectInstance(original);
        var hidden = ((MobEffectDurationAccessor)(Object)original).mite$getHiddenEffect();
        if (hidden != null) ((MobEffectDurationAccessor)(Object)result).mite$setHiddenEffect(copy(hidden));
        return result;
    }
}
