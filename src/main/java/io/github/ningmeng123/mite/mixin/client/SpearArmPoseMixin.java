package io.github.ningmeng123.mite.mixin.client;

import io.github.ningmeng123.mite.client.SpearAnimations;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Apply the braced pose before player outer clothing copies the arm rotation. @author NingMeng123 */
@Mixin(HumanoidModel.class)
public abstract class SpearArmPoseMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void mite$braceSpear(LivingEntity entity, float swing, float speed, float age, float yaw, float pitch, CallbackInfo ci) {
        SpearAnimations.poseArm((HumanoidModel<?>)(Object)this, entity, age);
    }
}
