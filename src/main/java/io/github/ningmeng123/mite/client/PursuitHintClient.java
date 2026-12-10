package io.github.ningmeng123.mite.client;

import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.config.MiteConfig;
import io.github.ningmeng123.mite.entity.PursuitDirections;
import io.github.ningmeng123.mite.network.PursuitHintPayloads.Reply;
import io.github.ningmeng123.mite.network.PursuitHintPayloads.Availability;
import io.github.ningmeng123.mite.network.PursuitHintPayloads.Request;
import io.github.ningmeng123.mite.network.PursuitHintPayloads.Trail;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Time-sliced client world reads, shared inside the sphere and targeted outside. @author NingMeng123 */
@EventBusSubscriber(modid = Mite.MOD_ID, value = Dist.CLIENT)
public final class PursuitHintClient {
    private record Field(ClientLevel level, BlockPos goal, long created, PursuitDirections search) {}
    private static volatile Field field;
    private record Job(PursuitDirections search, Map<Integer, BlockPos> starts) {}
    private static final class Batch {
        final ClientLevel level;
        final Request request;
        final ArrayDeque<Job> jobs = new ArrayDeque<>();
        final List<Trail> trails = new ArrayList<>();
        int ticks;
        boolean hasExtensions;
        Batch(ClientLevel level, Request request) { this.level = level; this.request = request; }
        void add(Map<Integer, BlockPos> starts, boolean extended) {
            Set<BlockPos> positions = Set.copyOf(starts.values());
            var previous = field;
            PursuitDirections search;
            if (!extended && previous != null && previous.level == level && previous.goal.equals(request.goal())
                    && level.getGameTime() - previous.created < 40) {
                search = previous.search;
                search.seek(positions);
            } else {
                search = new PursuitDirections(request.goal(), positions, extended, p -> standable(level, p));
                if (!extended) field = new Field(level, request.goal(), level.getGameTime(), search);
            }
            hasExtensions |= extended;
            jobs.add(new Job(search, starts));
        }
        boolean readyToReply() {
            if (hasExtensions || ticks < 6) return false;
            for (Job job : jobs) for (BlockPos start : job.starts.values())
                if (job.search.hasRoute(start)) return true;
            return false;
        }
        void collect(Job job) {
            job.starts.forEach((id, start) -> {
                byte[] steps = job.search.steps(start);
                if (steps.length != 0) trails.add(new Trail(id, start, steps));
            });
        }
    }
    private static Batch work;
    private static LocalPlayer announcedPlayer;
    private static ClientLevel announcedLevel;
    private static boolean announcedEnabled;
    private PursuitHintClient() {}

    public static void blockChanged(Level level, BlockPos pos) {
        var current = field;
        int radius = PursuitDirections.RADIUS + 2;
        if (current != null && current.level == level && current.goal.distSqr(pos) <= radius * radius) field = null;
    }

    @SubscribeEvent public static void chunkLoaded(ChunkEvent.Load event) {
        var current = field;
        if (current != null && current.level == event.getLevel()) field = null;
    }

    @SubscribeEvent public static void chunkUnloaded(ChunkEvent.Unload event) {
        var current = field;
        if (current != null && current.level == event.getLevel()) field = null;
    }

    public static void request(Request request) {
        var client = Minecraft.getInstance();
        var level = client.level;
        if (client.player == null || level == null || !level.dimension().location().equals(request.dimension())
                || client.player.blockPosition().distSqr(request.goal()) > 16
                || !client.player.connection.hasChannel(Reply.TYPE)) return;
        if (!MiteConfig.clientAssistedPathfindingEnabled()) {
            work = null; field = null;
            PacketDistributor.sendToServer(new Reply(request.id(), false, List.of()));
            return;
        }
        work = new Batch(level, request);
        Map<Integer, BlockPos> local = new HashMap<>();
        for (var pur : request.pursuers()) {
            if (!(level.getEntity(pur.id()) instanceof Zombie zombie)) continue;
            BlockPos start = zombie.blockPosition();
            int range = pur.extended() ? PursuitDirections.MAX_STEPS : PursuitDirections.RADIUS;
            if (start.distSqr(request.goal()) > range * range) continue;
            if (pur.extended()) work.add(Map.of(pur.id(), start), true);
            else local.put(pur.id(), start);
        }
        if (!local.isEmpty()) work.add(local, false);
    }

    private static boolean standable(ClientLevel level, BlockPos p) {
        if (level.isOutsideBuildHeight(p.below()) || level.isOutsideBuildHeight(p.above())) return false;
        var chunk = level.getChunkSource().getChunk(p.getX() >> 4, p.getZ() >> 4, ChunkStatus.FULL, false);
        if (chunk == null || !chunk.getBlockState(p).isAir() || !chunk.getBlockState(p.above()).isAir()) return false;
        BlockPos floor = p.below();
        return chunk.getBlockState(floor).isCollisionShapeFullBlock(level, floor);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var client = Minecraft.getInstance();
        boolean enabled = MiteConfig.clientAssistedPathfindingEnabled();
        if (client.player != null && client.level != null && (client.player != announcedPlayer
                || client.level != announcedLevel || enabled != announcedEnabled)) {
            if (client.player.connection.hasChannel(Availability.TYPE))
                PacketDistributor.sendToServer(new Availability(enabled));
            announcedPlayer = client.player; announcedLevel = client.level; announcedEnabled = enabled;
        }
        var current = field;
        if (current != null && (!enabled || current.level != client.level)) field = null;
        if (work == null) return;
        if (client.level != work.level || client.player == null || !client.player.connection.hasChannel(Reply.TYPE)) { work = null; return; }
        long deadline = System.nanoTime() + 1_000_000L;
        if (enabled && ++work.ticks < 30 && client.player.blockPosition().distSqr(work.request.goal()) <= 144) {
            while (!work.jobs.isEmpty() && System.nanoTime() < deadline) {
                Job job = work.jobs.removeFirst();
                if (job.search.advance(32, deadline)) work.collect(job);
                else work.jobs.addLast(job);
            }
            // Return available routes before the server's ordinary fallback deadline. The
            // unfinished normal field stays available for the next batch at the same target.
            if (!work.jobs.isEmpty() && !work.readyToReply()) return;
        }
        if (enabled) for (Job job : work.jobs) work.collect(job);
        PacketDistributor.sendToServer(new Reply(work.request.id(), enabled, enabled ? work.trails : List.of()));
        work = null;
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        work = null; field = null; announcedPlayer = null; announcedLevel = null;
    }
}
