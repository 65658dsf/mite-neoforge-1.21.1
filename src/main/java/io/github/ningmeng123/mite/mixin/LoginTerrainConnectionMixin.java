package io.github.ningmeng123.mite.mixin;

import io.github.ningmeng123.mite.network.TerrainReadyPayload;
import io.github.ningmeng123.mite.survival.LoginTerrain;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ServerboundClientInformationPacket;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundChatSessionUpdatePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.FutureChain;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Pending connections keep networking alive without ticking a detached player. @author NingMeng123 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class LoginTerrainConnectionMixin extends ServerCommonPacketListenerImpl {
    @Shadow public ServerPlayer player;
    @Shadow @Final private FutureChain chatMessageChain;
    protected LoginTerrainConnectionMixin(MinecraftServer server, Connection connection, CommonListenerCookie cookie) {
        super(server, connection, cookie);
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void mite$sendLoginTerrain(CallbackInfo ci) {
        if (!LoginTerrain.waiting(player)) return;
        keepConnectionAlive();
        LoginTerrain.tick(player);
        ci.cancel();
    }

    @Inject(method = "shouldHandleMessage", at = @At("HEAD"), cancellable = true)
    private void mite$holdGameplay(Packet<?> packet, CallbackInfoReturnable<Boolean> cir) {
        if (LoginTerrain.waiting(player) && !(packet instanceof ServerboundKeepAlivePacket)
                && !(packet instanceof ServerboundAcceptTeleportationPacket) && !(packet instanceof ServerboundClientInformationPacket)
                && !(packet instanceof ServerboundChatSessionUpdatePacket)
                && !(packet instanceof ServerboundCustomPayloadPacket custom && custom.payload() instanceof TerrainReadyPayload))
            cir.setReturnValue(false);
    }

    @Inject(method = "removePlayerFromWorld", at = @At("HEAD"), cancellable = true)
    private void mite$abandonLogin(CallbackInfo ci) {
        if (LoginTerrain.abort(player)) {
            chatMessageChain.close();
            player.getTextFilter().leave();
            ci.cancel();
        }
    }
}
