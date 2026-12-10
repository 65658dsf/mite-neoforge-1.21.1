package io.github.ningmeng123.mite.entity;

import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.config.MiteConfig;
import java.util.ArrayDeque;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.pathfinder.Path;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** All dimensions share one main-thread discovery budget. The queue rotates by player. @author NingMeng123 */
@EventBusSubscriber(modid = Mite.MOD_ID)
public final class CaveSearchScheduler {
    private static final long NANOS = 1_500_000L;
    private static final int MAX_SLICES = 12, MAX_JOBS = 256;
    private static final Map<MinecraftServer, State> SERVERS = new IdentityHashMap<>();
    private CaveSearchScheduler() {}

    static final class Group {
        final ServerPlayer player;
        final LivingEntity target;
        final CaveReachability field;
        final ArrayDeque<Job> queue = new ArrayDeque<>();
        int lastRequest;
        long slices, sharedRoutes, individualSearches;
        Group(State owner, ServerPlayer player, LivingEntity target, int now) {
            this.player = player; this.target = target; lastRequest = now;
            field = new CaveReachability(owner, player.serverLevel(), target.blockPosition());
        }
        boolean current() {
            return player.isAlive() && !player.isRemoved() && !player.isSpectator()
                    && player.level() == field.level && target == SourceMonsterTargeting.mountedTarget(player)
                    && target.blockPosition().equals(field.goal);
        }
    }

    static final class Job {
        final Group group;
        final PathfinderMob mob;
        long revision;
        int polledAt;
        boolean done;
        Path result;
        CaveWalkSearch walk;
        AsyncMeleePursuit.Fingerprint profile;
        Job(Group group, PathfinderMob mob, int now) {
            this.group = group; this.mob = mob; polledAt = now; revision = group.field.revision;
        }
        boolean eligible() {
            return group.current() && mob.isAlive() && !mob.isRemoved() && mob.getTarget() == null
                    && mob.level() == group.player.level() && mob.distanceToSqr(group.player) <= 24 * 24;
        }
        void advance(long deadline) {
            CaveReachability field = group.field;
            if (revision != field.revision) {
                walk = null; profile = null; revision = field.revision;
            }
            BlockPos start = mob.blockPosition();
            if (walk == null || field.dirty()) field.advance(mob, group.target, start, 24, deadline);
            if (field.dirty() || System.nanoTime() >= deadline) return;
            if (walk == null) {
                boolean reached = field.reached(start);
                if (!reached && !field.finished()) return;
                // A closed component proves a miss for small ground walkers. Wider
                // bodies use the real evaluator's offset coordinate and always fall back.
                if (!reached && mob.getBbWidth() < 1 && field.sealed()) { done = true; return; }
                var trail = reached ? field.trail(start) : null;
                walk = new CaveWalkSearch(mob, group.target, field, trail == null || trail.isEmpty() ? null : trail);
                profile = new AsyncMeleePursuit.Fingerprint(mob, group.target, false);
            }
            if (!profile.matches(mob, group.target, false)) { walk = null; profile = null; return; }
            walk.advance(6, deadline);
            if (walk.done) {
                result = walk.result;
                if (walk.usedIndividualSearch) group.individualSearches++;
                else if (result != null) group.sharedRoutes++;
                done = true; walk = null;
            }
        }
    }

    static final class State {
        final Map<ServerPlayer, Group> groups = new IdentityHashMap<>();
        final Map<PathfinderMob, Job> jobs = new IdentityHashMap<>();
        final ArrayDeque<Group> ready = new ArrayDeque<>();
        final Map<ServerLevel, Long2ObjectOpenHashMap<Set<CaveReachability>>> sections = new IdentityHashMap<>();
        int pumpedAt = Integer.MIN_VALUE;
        int consumedAt = Integer.MIN_VALUE, consumed;

        void watch(CaveReachability field, long section) {
            sections.computeIfAbsent(field.level, ignored -> new Long2ObjectOpenHashMap<>())
                    .computeIfAbsent(section, ignored -> new HashSet<>()).add(field);
        }
        void remove(Group g) {
            groups.remove(g.player);
            ready.remove(g);
            jobs.values().removeIf(j -> j.group == g);
            g.queue.clear();
            var bySection = sections.get(g.field.level);
            if (bySection != null) {
                for (long section : g.field.sections) {
                    Set<CaveReachability> fields = bySection.get(section);
                    fields.remove(g.field);
                    if (fields.isEmpty()) bySection.remove(section);
                }
                if (bySection.isEmpty()) sections.remove(g.field.level);
            }
        }
    }

    static void request(PathfinderMob mob, ServerPlayer player, int now) {
        State s = SERVERS.computeIfAbsent(player.server, ignored -> new State());
        if (s.jobs.size() >= MAX_JOBS || s.jobs.containsKey(mob)) return;
        Group g = s.groups.get(player);
        if (g != null && !g.current()) { s.remove(g); g = null; }
        if (g == null) {
            g = new Group(s, player, SourceMonsterTargeting.mountedTarget(player), now);
            s.groups.put(player, g);
        }
        g.lastRequest = now;
        Job j = new Job(g, mob, now);
        if (g.queue.isEmpty()) s.ready.addLast(g);
        g.queue.addLast(j); s.jobs.put(mob, j);
    }

    @Nullable static Job poll(ServerLevel level, PathfinderMob mob) {
        State s = SERVERS.get(level.getServer());
        if (s == null) return null;
        Job j = s.jobs.get(mob);
        if (j == null) return null;
        j.polledAt = level.getServer().getTickCount();
        if (!j.eligible() || j.done && j.revision != j.group.field.revision) {
            s.jobs.remove(mob);
            return null;
        }
        if (j.done) {
            if (j.result != null) {
                if (s.consumedAt != j.polledAt) { s.consumedAt = j.polledAt; s.consumed = 0; }
                // Full live collision checks on delivery are also capped across dimensions.
                if (s.consumed >= CavePlayerDiscovery.MAX_PROBES_PER_SERVER_TICK) return null;
                s.consumed++;
            }
            s.jobs.remove(mob);
        }
        return j;
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        State s = SERVERS.get(server);
        if (s == null) return;
        if (!MiteConfig.pursuitSearchBudgetEnabled()) { SERVERS.remove(server); return; }
        int now = server.getTickCount();
        if (s.pumpedAt == now) return;
        s.pumpedAt = now;
        if (Math.floorMod(now, 20) == 0) {
            for (Group g : java.util.List.copyOf(s.groups.values()))
                if (!g.current() || g.queue.isEmpty() && now - g.lastRequest > 120) s.remove(g);
            s.jobs.values().removeIf(j -> now - j.polledAt > 100 || !j.eligible());
        }
        long deadline = System.nanoTime() + NANOS;
        for (int slice = 0; slice < MAX_SLICES && !s.ready.isEmpty() && System.nanoTime() < deadline; slice++) {
            Group g = s.ready.removeFirst();
            if (!g.current()) { s.remove(g); continue; }
            Job j = g.queue.getFirst();
            if (s.jobs.get(j.mob) != j || !j.eligible() || now - j.polledAt > 100) {
                s.jobs.remove(j.mob, j);
                g.queue.removeFirst();
            } else {
                g.slices++;
                j.advance(deadline);
                if (j.done) g.queue.removeFirst();
            }
            if (!g.queue.isEmpty()) s.ready.addLast(g);
        }
    }

    public record Stats(long slices, long revisions, long rebuilds, int queued, long sharedRoutes, long individualSearches) {}
    public static Stats stats(ServerPlayer player) {
        State state = SERVERS.get(player.server);
        Group g = state == null ? null : state.groups.get(player);
        return g == null ? new Stats(0,0,0,0,0,0) : new Stats(g.slices, g.field.revision,
                g.field.resetCount, g.queue.size(), g.sharedRoutes, g.individualSearches);
    }

    public static void blockChanged(ServerLevel level, BlockPos pos) {
        State s = SERVERS.get(level.getServer());
        if (s == null) return;
        var bySection = s.sections.get(level);
        if (bySection == null) return;
        var fields = bySection.get(net.minecraft.core.SectionPos.asLong(pos));
        if (fields != null) for (var field : fields) field.changed(pos);
    }

    private static void chunkChanged(ChunkEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var chunk = event.getChunk().getPos();
        if (!level.getServer().isSameThread()) {
            level.getServer().execute(() -> chunkChanged(level, chunk));
            return;
        }
        chunkChanged(level, chunk);
    }

    private static void chunkChanged(ServerLevel level, net.minecraft.world.level.ChunkPos chunk) {
        State s = SERVERS.get(level.getServer());
        if (s == null) return;
        var bySection = s.sections.get(level);
        if (bySection == null) return;
        for (int y = level.getMinSection(); y < level.getMaxSection(); y++) {
            var fields = bySection.get(net.minecraft.core.SectionPos.asLong(chunk.x, y, chunk.z));
            if (fields != null) for (var field : fields) field.chunkChanged();
        }
    }
    @SubscribeEvent public static void loaded(ChunkEvent.Load event) { chunkChanged(event); }
    @SubscribeEvent public static void unloaded(ChunkEvent.Unload event) { chunkChanged(event); }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        State s = SERVERS.get(level.getServer());
        if (s != null) for (Group g : java.util.List.copyOf(s.groups.values())) if (g.field.level == level) s.remove(g);
    }
    @SubscribeEvent public static void stop(ServerStoppingEvent event) { SERVERS.remove(event.getServer()); }
}
