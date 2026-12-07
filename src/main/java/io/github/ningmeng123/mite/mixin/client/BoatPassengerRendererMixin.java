package io.github.ningmeng123.mite.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ningmeng123.mite.client.AcceleratedEntityRenderCompatibility;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;

/** Keep a seated player visible through the boat's water-mask pass. @author NingMeng123 */
@Mixin(PlayerRenderer.class)
public abstract class BoatPassengerRendererMixin {
    @WrapMethod(method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V")
    private void mite$renderBoatPassenger(AbstractClientPlayer player, float yaw, float partialTick, PoseStack pose,
            MultiBufferSource buffers, int light, Operation<Void> original) {
        int previousDepth = AcceleratedEntityRenderCompatibility.beginBoatPassenger(player);
        try {
            original.call(player, yaw, partialTick, pose, buffers, light);
        } finally {
            AcceleratedEntityRenderCompatibility.end(previousDepth);
        }
    }
}
