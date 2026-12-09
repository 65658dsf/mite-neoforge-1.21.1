package io.github.ningmeng123.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.ningmeng123.mite.entity.FourPersonRaft;
import net.minecraft.core.dispenser.BoatDispenseItemBehavior;
import net.minecraft.world.entity.vehicle.Boat;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Place the wider hull clear of the dispenser face. @author NingMeng123 */
@Mixin(BoatDispenseItemBehavior.class)
public abstract class RaftDispenserMixin {
    @Shadow @Final private Boat.Type type;

    @ModifyExpressionValue(method = "execute", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/EntityType;getWidth()F"))
    private float mite$dispensedHullWidth(float width) {
        return type == FourPersonRaft.TYPE.getValue() ? FourPersonRaft.WIDTH : width;
    }
}
