package io.github.ningmeng123.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.ningmeng123.mite.entity.MobConversionEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;

/** Water conversion discards the source before the completion event can inspect its buffs. @author NingMeng123 */
@Mixin(Mob.class)
public abstract class MobConversionEffectsMixin {
    @WrapMethod(method = "convertTo")
    private <T extends Mob> T mite$preserveConversionBuffs(EntityType<T> type, boolean keepEquipment, Operation<T> original) {
        Mob source = (Mob)(Object)this;
        if (source.level().isClientSide) return original.call(type, keepEquipment);
        var effects = MobConversionEffects.capture(source);
        T converted = original.call(type, keepEquipment);
        if (converted != null) effects.forEach(converted::addEffect);
        return converted;
    }
}
