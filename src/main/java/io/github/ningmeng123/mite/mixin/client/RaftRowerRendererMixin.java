package io.github.ningmeng123.mite.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ningmeng123.mite.client.RaftRowingAnimation;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keep the torso facing the seat and apply grip poses after player animation mods. @author NingMeng123 */
@Mixin(LivingEntityRenderer.class)
public abstract class RaftRowerRendererMixin<T extends LivingEntity, M extends EntityModel<T>> {
    @Shadow protected M model;

    @ModifyExpressionValue(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;rotLerp(FFF)F", ordinal = 0))
    private float mite$alignRower(float bodyYaw, T entity, float yaw, float partial) {
        var raft = RaftRowingAnimation.riddenRaft(entity);
        return raft == null ? bodyYaw : Mth.lerp(partial, raft.yRotO, raft.getYRot());
    }

    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V", shift = At.Shift.AFTER))
    private void mite$gripSeatPaddle(T entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers,
            int light, CallbackInfo ci) {
        var raft = RaftRowingAnimation.riddenRaft(entity);
        if (raft != null && model instanceof PlayerModel<?> playerModel) {
            RaftRowingAnimation.poseArms(playerModel, entity, raft, partial);
        }
    }
}
