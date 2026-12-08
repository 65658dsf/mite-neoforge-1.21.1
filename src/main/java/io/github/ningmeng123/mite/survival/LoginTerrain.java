package io.github.ningmeng123.mite.survival;

import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.network.TerrainReadyPayload;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.network.protocol.game.ClientboundSetChunkCacheCenterPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.embeddedt.modernfix.duck.suspend_integrated_server_during_load.IDeferrableIntegratedServer;

/** A connection can receive terrain without registering a living entity or a full player view. @author NingMeng123 */
@EventBusSubscriber(modid = Mite.MOD_ID)
public final class LoginTerrain {
    private static final TicketType<Integer> TICKET = TicketType.create("mite_login_terrain", Integer::compare);
    // Packet acceptance also reads membership from the network thread. All transitions run on the server thread.
    private static final Map<ServerPlayer, LoginTerrain> WAITING = new ConcurrentHashMap<>();
    private final ServerPlayer player;
    private final ServerLevel level;
    private final ChunkPos center;
    private final BlockPos landing;
    private final List<ChunkPos> unsent;
    private final Runnable admit;
    private final Runnable abandon;
    private int connectionTicks;
    private boolean challenged;

    private LoginTerrain(ServerPlayer player, Runnable admit, Runnable abandon) {
        this.player = player;
        level = player.serverLevel();
        this.admit = admit;
        this.abandon = abandon;
        center = player.chunkPosition();
        landing = player.blockPosition();
        unsent = new ArrayList<>(ChunkPos.rangeClosed(center, 1).sorted(Comparator.comparingInt(center::distanceSquared)).toList());
    }

    public static void begin(ServerPlayer player, Runnable admit, Runnable abandon) {
        var join = new LoginTerrain(player, admit, abandon);
        WAITING.put(player, join);
        join.level.getChunkSource().addRegionTicket(TICKET, join.center, 2, player.getId());
        if (!player.connection.hasChannel(TerrainReadyPayload.TYPE)) {
            player.connection.disconnect(Component.translatable("multiplayer.disconnect.incompatible", Mite.MOD_ID));
            return;
        }
        // Deferred placement skips ModernFix's placeNewPlayer RETURN notification. Once the
        // local client has a play connection, its paused server can stop ticking connections
        // altogether. Resume here so the landing chunks and challenge can be sent.
        if (player.connection.getConnection().isMemoryConnection() && ModList.get().isLoaded("modernfix")
                && player.server instanceof IDeferrableIntegratedServer integrated) {
            integrated.mfix$markClientLoadFinished();
        }
        player.connection.teleport(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
        player.connection.send(new ClientboundSetChunkCacheCenterPacket(join.center.x, join.center.z));
        player.server.getPlayerList().sendLevelInfo(player, player.serverLevel());
    }

    public static boolean waiting(ServerPlayer player) { return WAITING.containsKey(player); }

    public static Component checkReservation(MinecraftServer server, UUID id, int freeSlots, boolean bypassLimit) {
        int reserved = 0;
        for (var player : WAITING.keySet()) {
            if (player.server != server) continue;
            if (player.getUUID().equals(id)) return net.minecraft.server.players.PlayerList.DUPLICATE_LOGIN_DISCONNECT_MESSAGE;
            reserved++;
        }
        return reserved >= freeSlots && !bypassLimit ? Component.translatable("multiplayer.disconnect.server_full") : null;
    }

    public static void tick(ServerPlayer player) {
        var join = WAITING.get(player);
        if (join == null) return;
        // Count opportunities to process this connection independently of world ticks.
        if (++join.connectionTicks >= 20 * 120) {
            player.connection.disconnect(Component.translatable("disconnect.timeout"));
            return;
        }
        if (join.challenged) return;
        var level = player.serverLevel();
        var chunks = level.getChunkSource();
        int sent = 0;
        for (var it = join.unsent.iterator(); it.hasNext() && sent < 2;) {
            var pos = it.next();
            var chunk = chunks.chunkMap.getChunkToSend(pos.toLong());
            if (chunk == null) continue;
            player.connection.send(chunk.getAuxLightManager(pos).sendLightDataTo(
                    new ClientboundLevelChunkWithLightPacket(chunk, chunks.getLightEngine(), null, null)));
            it.remove();
            sent++;
        }
        if (join.unsent.isEmpty()) {
            join.challenged = true;
            PacketDistributor.sendToPlayer(player, new TerrainReadyPayload(join.landing));
        }
    }

    public static void ready(ServerPlayer player, BlockPos landing) {
        var join = WAITING.get(player);
        if (join == null || !join.challenged || !join.landing.equals(landing) || !player.connection.isAcceptingMessages()) return;
        WAITING.remove(player);
        try {
            join.admit.run();
        } finally {
            join.releaseTicket();
        }
    }

    public static boolean abort(ServerPlayer player) {
        var join = WAITING.remove(player);
        if (join == null) return false;
        join.releaseTicket();
        join.abandon.run();
        return true;
    }

    private void releaseTicket() {
        level.getChunkSource().removeRegionTicket(TICKET, center, 2, player.getId());
    }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) {
        for (var player : WAITING.keySet()) {
            if (player.server == event.getServer()) player.connection.disconnect(Component.translatable("multiplayer.disconnect.server_shutdown"));
        }
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        // A closing Netty channel may never run its disconnect callback after the last tick.
        WAITING.keySet().removeIf(player -> player.server == event.getServer());
    }
}
