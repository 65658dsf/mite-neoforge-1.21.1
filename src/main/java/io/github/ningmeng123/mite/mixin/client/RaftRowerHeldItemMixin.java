package io.github.ningmeng123.mite.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ningmeng123.mite.client.RaftRowingAnimation;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Leave both rendered hands free to grip the shaft. @author NingMeng123 */
@Mixin(ItemInHandLayer.class)
public abstract class RaftRowerHeldItemMixin {
    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
            at = @At("HEAD"), cancellable = true)
    private void mite$handsOnPaddle(PoseStack pose, MultiBufferSource buffers, int light, LivingEntity entity,
            float swing, float speed, float partial, float age, float yaw, float pitch, CallbackInfo ci) {
        if (RaftRowingAnimation.riddenRaft(entity) != null) ci.cancel();
    }
}
