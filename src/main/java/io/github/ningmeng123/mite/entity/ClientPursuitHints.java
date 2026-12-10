package io.github.ningmeng123.mite.entity;

import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.config.MiteConfig;
import io.github.ningmeng123.mite.network.PursuitHintPayloads;
import io.github.ningmeng123.mite.network.PursuitHintPayloads.Pursuer;
import io.github.ningmeng123.mite.network.PursuitHintPayloads.Reply;
import io.github.ningmeng123.mite.network.PursuitHintPayloads.Request;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** A session belongs to the target player. Pursuit extensions belong to individual zombies. @author NingMeng123 */
@EventBusSubscriber(modid = Mite.MOD_ID)
public final class ClientPursuitHints {
    private static final int TIMEOUT = 40, MAX_AGE = 80;
    private static final Map<ServerPlayer, Session> SESSIONS = new WeakHashMap<>();
    private static final Map<PathfinderMob, Chase> CHASES = new WeakHashMap<>();
    private static long sequence;
    private static final class Chase {
        final int playerId;
        final Session session;
        long waitingUntil, nextAttempt, triedSharedId;
        Hint hint;
        Chase(ServerPlayer p, Session session) { playerId = p.getId(); this.session = session; }
    }
    record Hint(long id, BlockPos goal, List<BlockPos> route, long expires) {}
    private record Assignment(Chase chase, boolean extended) {}
    private record Suffix(Hint hint, int first) {}
    private static final class Session {
        final ResourceKey<Level> dimension;
        final LinkedHashSet<Integer> queue = new LinkedHashSet<>();
        final Map<Integer, Assignment> outstanding = new HashMap<>();
        final LinkedHashMap<BlockPos, Suffix> paths = new LinkedHashMap<>();
        long sharedId;
        BlockPos sharedGoal;
        long pendingId, requestedAt, nextRequest;
        BlockPos goal;
        final List<BlockPos> footsteps = new ArrayList<>();
        Session(ServerPlayer p) { dimension = p.level().dimension(); }

        // Extend the client's route with the target's observed steps while its reply is in flight.
        // Teleports and unsupported height changes require a new request.
        void track(BlockPos feet) {
            if (footsteps.isEmpty()) return;
            BlockPos last = footsteps.getLast();
            int dx = Math.abs(feet.getX() - last.getX()), dz = Math.abs(feet.getZ() - last.getZ());
            int dy = feet.getY() - last.getY();
            if (dx == 0 && dz == 0 && Math.abs(dy) <= 1) return;
            if (dx > 1 || dz > 1 || dy < -2 || dy > 1 || dx + dz == 0 || footsteps.size() >= 20) {
                footsteps.clear();
                return;
            }
            int previous = footsteps.indexOf(feet);
            if (previous < 0) footsteps.add(feet);
            else footsteps.subList(previous + 1, footsteps.size()).clear();
        }

        List<BlockPos> appendFootsteps(List<BlockPos> route) {
            if (route.isEmpty() || footsteps.isEmpty()) return List.of();
            if (footsteps.size() == 1) return route;
            if (!route.getLast().equals(footsteps.getFirst())) return List.of();
            var result = new ArrayList<>(route);
            for (int i = 1; i < footsteps.size(); i++) {
                BlockPos step = footsteps.get(i);
                int previous = result.indexOf(step);
                if (previous < 0) result.add(step);
                else result.subList(previous + 1, result.size()).clear();
            }
            return result.size() <= PursuitDirections.MAX_STEPS + 1 ? result : List.of();
        }
    }
    private ClientPursuitHints() {}

    public static void availability(ServerPlayer p, boolean enabled) {
        if (!enabled) { SESSIONS.remove(p); return; }
        if (p.connection == null || !p.connection.hasChannel(Request.TYPE) || !p.connection.hasChannel(Reply.TYPE)) return;
        Session previous = SESSIONS.get(p);
        if (previous == null || previous.dimension != p.level().dimension()) SESSIONS.put(p, new Session(p));
    }

    static boolean supported(PathfinderMob mob, LivingEntity target) {
        return mob instanceof Zombie && target instanceof ServerPlayer p && SESSIONS.containsKey(p) && mob.getTarget() == target
                && MiteConfig.clientAssistedPathfindingEnabled() && p.level() == mob.level()
                && p.isAlive() && !p.isSpectator() && !p.isCreative() && !mob.isPassenger()
                && mob.getNavigation() instanceof GroundPathNavigation && mob.getBbWidth() <= 1F && mob.getBbHeight() <= 2F
                && (p.server.isDedicatedServer() || p.server.getPlayerCount() >= 2);
    }

    /** New chases qualify inside the player's cube. An established chase keeps its own extension. */
    public static boolean admit(PathfinderMob mob, LivingEntity target) {
        if (!supported(mob, target)) return true;
        ServerPlayer p = (ServerPlayer)target;
        Session session = SESSIONS.get(p);
        if (session.dimension != p.level().dimension()) return true;
        if (chase(mob, p) != null) return true;
        if (!HostileAiRange.inside(mob, p) && !MeleePursuitPaths.followingKnownRoute(mob, p)) return false;
        CHASES.put(mob, new Chase(p, session));
        return true;
    }

    static boolean extended(PathfinderMob mob, LivingEntity target) {
        return mob.distanceToSqr(target) > PursuitDirections.RADIUS * PursuitDirections.RADIUS
                && supported(mob, target) && chase(mob, target) != null;
    }

    /** The first distant acquisition is now a real pursuit after the server installs a reachable path. */
    static void followingDistantRoute(PathfinderMob mob, LivingEntity target, Path path) {
        if (supported(mob, target) && path.canReach() && mob.getNavigation().getPath() == path
                && !path.isDone() && chase(mob, target) == null) {
            ServerPlayer player = (ServerPlayer)target;
            CHASES.put(mob, new Chase(player, SESSIONS.get(player)));
        }
    }

    /** Used only for keeping an existing target. Acquisition still uses the mob's normal senses. */
    public static double continuingRange(Mob mob, double normalRange) {
        Player cubeTarget = HostileAiRange.playerOf(mob, mob.getTarget());
        if (cubeTarget != null && HostileAiRange.hostile(mob) && HostileAiRange.inside(mob, cubeTarget))
            normalRange = Math.max(normalRange, Math.sqrt(mob.distanceToSqr(mob.getTarget())) + 0.001);
        if (mob instanceof Zombie zombie && zombie.getTarget() instanceof ServerPlayer player
                && chase(zombie, player) != null && supported(zombie, player))
            return Math.max(normalRange, PursuitDirections.MAX_STEPS);
        return normalRange;
    }

    @Nullable private static Chase chase(PathfinderMob mob, LivingEntity target) {
        Chase c = CHASES.get(mob);
        return c != null && c.playerId == target.getId() && target == mob.getTarget()
                && c.session == SESSIONS.get(target) && c.session.dimension == mob.level().dimension() ? c : null;
    }

    static void request(PathfinderMob mob, LivingEntity target) {
        request(mob, target, true);
    }

    /** A running server search can consume its own result while this reply is still in flight. */
    static void requestWhileSearching(PathfinderMob mob, LivingEntity target) {
        request(mob, target, false);
    }

    private static void request(PathfinderMob mob, LivingEntity target, boolean waitForReply) {
        if (!supported(mob, target)) return;
        Chase chase = chase(mob, target);
        if (chase == null) return;
        ServerPlayer p = (ServerPlayer)target;
        long now = p.server.getTickCount();
        if (now < chase.nextAttempt) return;
        Session s = chase.session;
        if (s.outstanding.containsKey(mob.getId()) || s.queue.size() >= 128) return;
        boolean extended = mob.distanceToSqr(p) > PursuitDirections.RADIUS * PursuitDirections.RADIUS;
        if (s.queue.add(mob.getId()) && waitForReply) chase.waitingUntil = now + (extended ? TIMEOUT : 12);
    }

    static boolean waiting(PathfinderMob mob) {
        LivingEntity target = mob.getTarget();
        Chase c = target instanceof ServerPlayer ? chase(mob, target) : null;
        return c != null && ((ServerPlayer)target).server.getTickCount() < c.waitingUntil
                && MiteConfig.clientAssistedPathfindingEnabled();
    }

    static void invalidate(PathfinderMob mob) {
        Chase c = CHASES.get(mob);
        if (c == null) return;
        c.hint = null;
        c.waitingUntil = 0;
        c.session.queue.remove(mob.getId());
        c.session.outstanding.remove(mob.getId());
    }

    @SubscribeEvent public static void dispatch(ServerTickEvent.Post event) {
        long now = event.getServer().getTickCount();
        for (var entry : SESSIONS.entrySet()) {
            var p = entry.getKey();
            Session s = entry.getValue();
            if (p == null || p.server != event.getServer() || p.isRemoved() || p.level().dimension() != s.dimension) continue;
            if (s.pendingId != 0 && now - s.requestedAt < TIMEOUT) {
                s.track(p.blockPosition());
                continue;
            }
            if (s.pendingId != 0) {
                for (Assignment assignment : s.outstanding.values()) {
                    assignment.chase.waitingUntil = 0;
                    assignment.chase.nextAttempt = now + 10;
                }
                s.pendingId = 0;
                s.outstanding.clear();
            }
            if (now < s.nextRequest || s.queue.isEmpty() || !MiteConfig.clientAssistedPathfindingEnabled()) continue;
            var ids = s.queue.iterator();
            var pursuers = new ArrayList<Pursuer>();
            while (ids.hasNext() && pursuers.size() < PursuitHintPayloads.MAX_MOBS) {
                int id = ids.next();
                ids.remove();
                if (!(p.serverLevel().getEntity(id) instanceof PathfinderMob mob) || !supported(mob, p)) continue;
                Chase chase = chase(mob, p);
                if (chase == null) continue;
                boolean extended = mob.distanceToSqr(p) > PursuitDirections.RADIUS * PursuitDirections.RADIUS;
                s.outstanding.put(id, new Assignment(chase, extended));
                pursuers.add(new Pursuer(id, extended));
                chase.nextAttempt = now + TIMEOUT;
            }
            if (pursuers.isEmpty()) continue;
            s.goal = p.blockPosition(); s.requestedAt = now; s.nextRequest = now + 4; s.pendingId = ++sequence;
            s.footsteps.clear(); s.footsteps.add(s.goal);
            PacketDistributor.sendToPlayer(p, new Request(s.pendingId, s.dimension.location(), s.goal, pursuers));
        }
    }

    public static void receive(ServerPlayer player, Reply reply) {
        Session s = SESSIONS.get(player);
        if (s == null || s.pendingId == 0 || reply.id() != s.pendingId || s.dimension != player.level().dimension()) return;
        s.pendingId = 0;
        long now = player.server.getTickCount();
        s.track(player.blockPosition());
        boolean fresh = reply.enabled() && now - s.requestedAt < TIMEOUT && !s.footsteps.isEmpty()
                && MiteConfig.clientAssistedPathfindingEnabled();
        for (Assignment assignment : s.outstanding.values()) {
            assignment.chase.waitingUntil = 0; assignment.chase.nextAttempt = now + 10;
        }
        if (!reply.enabled()) { availability(player, false); return; }
        if (fresh) for (var trail : reply.trails()) {
            Assignment assignment = s.outstanding.remove(trail.mobId());
            if (assignment == null || !(player.serverLevel().getEntity(trail.mobId()) instanceof PathfinderMob mob)
                    || mob.blockPosition().distSqr(trail.start()) > 16) continue;
            Chase c = chase(mob, player);
            if (c != assignment.chase) continue;
            List<BlockPos> route = s.appendFootsteps(PursuitDirections.decode(trail.start(), trail.steps(), s.goal, assignment.extended));
            if (!route.isEmpty()) {
                c.hint = new Hint(reply.id(), s.footsteps.getLast(), route, s.requestedAt + MAX_AGE);
                c.nextAttempt = now + 20;
            }
        }
        s.outstanding.clear();
    }

    @Nullable static Hint hint(PathfinderMob mob, LivingEntity target, long previousId) {
        if (!supported(mob, target)) return null;
        Chase c = chase(mob, target);
        if (c == null) return null;
        long now = ((ServerPlayer)target).server.getTickCount();
        if (c.hint != null && c.hint.id != previousId && now < c.hint.expires
                && c.hint.goal.distSqr(target.blockPosition()) <= 4) {
            int index = c.hint.route.indexOf(mob.blockPosition());
            if (index >= 0) return new Hint(c.hint.id, c.hint.goal, c.hint.route.subList(index, c.hint.route.size()), c.hint.expires);
        }
        Session s = c.session;
        if (!target.blockPosition().equals(s.sharedGoal)) return null;
        Suffix suffix = s.paths.get(mob.blockPosition());
        if (suffix == null || suffix.hint.id == previousId || suffix.hint.id == c.triedSharedId || now >= suffix.hint.expires) return null;
        Hint route = suffix.hint;
        return new Hint(route.id, route.goal, route.route.subList(suffix.first, route.route.size()), route.expires);
    }

    static void consume(PathfinderMob mob, long id) {
        Chase chase = CHASES.get(mob);
        if (chase == null) return;
        if (id < 0) chase.triedSharedId = id;
        else if (chase.hint != null && chase.hint.id == id) chase.hint = null;
    }

    /** A second zombie on the same trail can replay its suffix with its own native evaluator. */
    static void share(PathfinderMob mob, LivingEntity target, Path path) {
        if (!supported(mob, target) || path.getNodeCount() < 2 || path.getNodeCount() > PursuitDirections.MAX_STEPS + 1) return;
        Session session = SESSIONS.get((ServerPlayer)target);
        BlockPos goal = target.blockPosition();
        if (!goal.equals(session.sharedGoal)) {
            session.paths.clear();
            session.sharedGoal = goal;
        }
        var points = new ArrayList<BlockPos>(path.getNodeCount());
        for (int i = 0; i < path.getNodeCount(); i++) {
            Node node = path.getNode(i);
            // The replay accepts only ordinary walkable edges. Never share a hazardous shortcut.
            BlockPos pos = node.asBlockPos();
            if (node.type != PathType.WALKABLE || node.costMalus != 0F
                    || goal.distSqr(pos) > PursuitDirections.RADIUS * PursuitDirections.RADIUS) return;
            points.add(pos);
        }
        long now = ((ServerPlayer)target).server.getTickCount();
        Hint hint = new Hint(--session.sharedId, goal, List.copyOf(points), now + MAX_AGE);
        for (int i = 0; i < points.size() - 1; i++) {
            session.paths.putLast(points.get(i), new Suffix(hint, i));
            if (session.paths.size() > 512) session.paths.pollFirstEntry();
        }
    }

    static void forget(Zombie mob) {
        Chase previous = CHASES.remove(mob);
        if (previous != null) {
            previous.session.queue.remove(mob.getId());
            previous.session.outstanding.remove(mob.getId());
            MeleePursuitPaths.invalidate(mob);
        }
    }

    /** Replay each directed edge through the same mob-specific evaluator used by the server's A*. */
    @Nullable static Path validate(PathfinderMob mob, LivingEntity target, List<BlockPos> route,
            WalkNodeEvaluator evaluator, PathNavigationRegion region, boolean vanilla) {
        if (route.isEmpty() || !route.getFirst().equals(mob.blockPosition())) return null;
        for (BlockPos pos : route) {
            if (!mob.level().hasChunkAt(pos) || !mob.level().getWorldBorder().isWithinBounds(pos)
                    || !mob.isWithinRestriction(pos)) return null;
        }
        evaluator.prepare(region, mob);
        try {
            Node current = evaluator.getStart();
            if (current == null || !current.asBlockPos().equals(route.getFirst()) || current.type != PathType.WALKABLE) return null;
            List<Node> nodes = new ArrayList<>();
            nodes.add(current);
            Node[] neighbors = new Node[32];
            for (int i = 1; i < route.size(); i++) {
                int count = evaluator.getNeighbors(neighbors, current);
                Node next = null;
                for (int j = 0; j < count; j++) {
                    Node candidate = neighbors[j];
                    if (candidate.type == PathType.WALKABLE && candidate.costMalus == 0F
                            && candidate.asBlockPos().equals(route.get(i))) { next = candidate; break; }
                }
                if (next == null) return null;
                nodes.add(next);
                current = next;
                if (current.asBlockPos().distSqr(target.blockPosition()) <= 4D) {
                    Path candidate = new Path(nodes, target.blockPosition(), true);
                    if (vanilla ? MeleePursuitPaths.completeVanillaRouteClear(mob, candidate, target)
                            : MeleePursuitPaths.completeRouteClear(mob, candidate, target)) return candidate;
                }
            }
            return null;
        } finally { evaluator.done(); }
    }
}
