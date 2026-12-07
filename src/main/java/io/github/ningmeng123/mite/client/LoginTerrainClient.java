package io.github.ningmeng123.mite.client;

import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.network.TerrainReadyPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Keep the camera at the saved landing while its first terrain is being rendered. @author NingMeng123 */
@EventBusSubscriber(modid = Mite.MOD_ID, value = Dist.CLIENT)
public final class LoginTerrainClient {
    private static LocalPlayer waiting;
    private static TerrainReadyPayload challenge;

    private LoginTerrainClient() {}

    @SubscribeEvent
    public static void login(ClientPlayerNetworkEvent.LoggingIn event) {
        var connection = event.getPlayer().connection;
        waiting = connection.hasChannel(TerrainReadyPayload.TYPE) ? event.getPlayer() : null;
        challenge = null;
    }

    public static boolean waiting(LocalPlayer player) { return waiting == player; }

    public static void expect(TerrainReadyPayload payload) { challenge = payload; }

    public static boolean holdTerrainScreen() {
        return waiting != null && (challenge == null || !landingRendered(Minecraft.getInstance()));
    }

    private static boolean landingRendered(Minecraft client) {
        if (client.level == null || client.player != waiting) return false;
        var pos = challenge.landing();
        return client.level.getChunkSource().getChunk(pos.getX() >> 4, pos.getZ() >> 4, ChunkStatus.FULL, false) != null
                && (client.level.isOutsideBuildHeight(pos) || client.levelRenderer.isSectionCompiled(pos));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var client = Minecraft.getInstance();
        if (challenge == null || waiting == null || client.getOverlay() != null
                || (client.screen != null && !(client.screen instanceof DeathScreen)) || !landingRendered(client)) return;
        PacketDistributor.sendToServer(challenge);
        waiting = null;
        challenge = null;
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        waiting = null;
        challenge = null;
    }
}
