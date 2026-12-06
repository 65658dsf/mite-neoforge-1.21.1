package io.github.ningmeng123.mite.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode;
import dev.kosmx.playerAnim.impl.IAnimatedPlayer;
import io.github.ningmeng123.mite.client.BetterCombatPlayerAnimationState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Only draw the configured arm geometry inside Better Combat's first-person camera. @author NingMeng123 */
@Mixin(LivingEntityRenderer.class)
public abstract class BetterCombatFirstPersonModelMixin {
    @WrapOperation(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"))
    private void mite$renderFirstPersonArms(EntityModel<?> model, PoseStack pose, VertexConsumer vertices,
            int light, int overlay, int color, Operation<Void> original, @Local(argsOnly = true) LivingEntity entity) {
        if (!(entity instanceof LocalPlayer player) || !FirstPersonMode.isFirstPersonPass()
                || Minecraft.getInstance().getCameraEntity() != player || !(model instanceof PlayerModel<?> skin)
                || !BetterCombatPlayerAnimationState.active(player)) {
            original.call(model, pose, vertices, light, overlay, color);
            return;
        }
        // Custom player models can draw head/body geometry even after Player Animator hides the vanilla parts.
        // Held items are rendered by the subsequent layer, independently of skin visibility.
        var arms = ((IAnimatedPlayer) player).playerAnimator_getAnimation().getFirstPersonConfiguration();
        if (arms.isShowRightArm()) {
            skin.rightArm.render(pose, vertices, light, overlay, color);
            skin.rightSleeve.render(pose, vertices, light, overlay, color);
        }
        if (arms.isShowLeftArm()) {
            skin.leftArm.render(pose, vertices, light, overlay, color);
            skin.leftSleeve.render(pose, vertices, light, overlay, color);
        }
    }
}
