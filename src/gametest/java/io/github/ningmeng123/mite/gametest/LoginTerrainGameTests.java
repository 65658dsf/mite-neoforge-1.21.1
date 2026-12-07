package io.github.ningmeng123.mite.gametest;

import com.mojang.authlib.GameProfile;
import io.github.ningmeng123.mite.network.TerrainReadyPayload;
import io.github.ningmeng123.mite.survival.LoginTerrain;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.configuration.ConfigurationProtocols;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/** Exercise the real play listener and entity registry across a slow or abandoned login. @author NingMeng123 */
@GameTestHolder("mite_login_terrain")
@PrefixGameTestTemplate(false)
public final class LoginTerrainGameTests {
    private LoginTerrainGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 220)
    public static void terrainAcknowledgementAdmitsExactlyOnce(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var list = server.getPlayerList();
        var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "terrain-test"), false);
        var connection = new Connection(PacketFlow.SERVERBOUND);
        var channel = new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        connection.setupInboundProtocol(ConfigurationProtocols.SERVERBOUND, new ServerConfigurationPacketListenerImpl(server, connection, cookie));
        var player = list.getPlayerForLogin(cookie.gameProfile(), cookie.clientInformation());
        list.placeNewPlayer(connection, player, cookie);
        var level = player.serverLevel();
        LoginTerrain.ready(player, player.blockPosition());
        h.assertTrue(LoginTerrain.waiting(player) && level.getEntity(player.getUUID()) == null
                && !level.players().contains(player) && list.getPlayer(player.getUUID()) == null, "No entity before terrain has been sent");
        h.assertTrue(!player.connection.shouldHandleMessage(new ServerboundMovePlayerPacket.StatusOnly(true)), "Detached players cannot move");
        h.assertTrue(list.canPlayerLogin(connection.getRemoteAddress(), cookie.gameProfile()) != null, "Pending UUID is reserved");
        h.startSequence().thenWaitUntil(() -> {
            player.connection.tick();
            channel.runPendingTasks();
            h.assertTrue(channel.outboundMessages().stream().anyMatch(packet -> packet instanceof ClientboundCustomPayloadPacket custom
                    && custom.payload() instanceof TerrainReadyPayload), "All landing chunks are ready to render");
        }).thenExecuteFor(65, () -> {
            player.connection.tick();
            h.assertTrue(level.getEntity(player.getUUID()) == null && !level.players().contains(player),
                    "The player stays outside mob targeting throughout a slow client load");
        }).thenExecute(() -> {
            LoginTerrain.ready(player, player.blockPosition().above());
            h.assertTrue(level.getEntity(player.getUUID()) == null, "A mismatched acknowledgement cannot admit a player");
            LoginTerrain.ready(player, player.blockPosition());
            LoginTerrain.ready(player, player.blockPosition());
            h.assertTrue(level.getEntity(player.getUUID()) == player && list.getPlayer(player.getUUID()) == player
                    && level.players().stream().filter(p -> p == player).count() == 1, "One matching confirmation publishes exactly one entity");
            list.remove(player);
            channel.finishAndReleaseAll();
        }).thenSucceed();
    }

    @GameTest(template = "empty")
    public static void disconnectAbandonsTerrainReservation(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "terrain-abort"), false);
        var connection = new Connection(PacketFlow.SERVERBOUND);
        var channel = new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        connection.setupInboundProtocol(ConfigurationProtocols.SERVERBOUND, new ServerConfigurationPacketListenerImpl(server, connection, cookie));
        ServerPlayer player = server.getPlayerList().getPlayerForLogin(cookie.gameProfile(), cookie.clientInformation());
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        h.assertTrue(LoginTerrain.waiting(player), "The network login is staged");
        player.connection.onDisconnect(new DisconnectionDetails(Component.literal("test disconnect")));
        LoginTerrain.ready(player, player.blockPosition());
        h.assertTrue(!LoginTerrain.waiting(player) && player.serverLevel().getEntity(player.getUUID()) == null
                && server.getPlayerList().canPlayerLogin(connection.getRemoteAddress(), cookie.gameProfile()) == null,
                "Disconnect releases the reservation and a late acknowledgement does nothing");
        channel.finishAndReleaseAll();
        h.succeed();
    }
}
