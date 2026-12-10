package io.github.ningmeng123.mite.entity;

import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;

/** Native directed edges for one cave mob. Both trail replay and fallback A* can yield. @author NingMeng123 */
final class CaveWalkSearch {
    private record Visit(Node node, Visit parent, float cost, float length, double priority) {}
    private final PriorityQueue<Visit> open = new PriorityQueue<>(Comparator.comparingDouble(Visit::priority));
    private final Long2FloatOpenHashMap best = new Long2FloatOpenHashMap();
    private final Node[] neighbors = new Node[32];
    private final PathfinderMob mob;
    private final LivingEntity target;
    private final CaveReachability field;
    private MeleePursuitPaths.WalkingGraph graph;
    private List<BlockPos> trail;
    private Visit cursor;
    private int trailIndex, visited;
    private boolean initialized, hot;
    boolean done, usedIndividualSearch;
    Path result;

    CaveWalkSearch(PathfinderMob mob, LivingEntity target, CaveReachability field, @Nullable List<BlockPos> trail) {
        this.mob = mob;
        this.target = target;
        this.field = field;
        this.trail = trail;
        best.defaultReturnValue(Float.POSITIVE_INFINITY);
    }

    void advance(int quota, long deadline) {
        if (graph == null) {
            graph = MeleePursuitPaths.caveGraph(mob, hot, trail);
            graph.region().observeReads(field::watchNative);
        }
        var evaluator = graph.nodes();
        evaluator.prepare(graph.region(), mob);
        try {
            if (!initialized) {
                Node start = evaluator.getStart();
                if (start == null) { done = true; return; }
                cursor = new Visit(start, null, 0, 0, 0);
                if (trail != null && !start.asBlockPos().equals(trail.getFirst())) { startIndividualSearch(); return; }
                open.add(cursor);
                best.put(start.asBlockPos().asLong(), 0);
                initialized = true;
            }
            for (int i = 0; i < quota && System.nanoTime() < deadline; i++) {
                if (trail != null) {
                    if (finish(cursor)) return;
                    Visit next = null;
                    if (++trailIndex < trail.size()) {
                        int count = evaluator.getNeighbors(neighbors, cursor.node);
                        for (int j = 0; j < count; j++) {
                            Node node = neighbors[j];
                            if (node.asBlockPos().equals(trail.get(trailIndex)) && mob.isWithinRestriction(node.asBlockPos())) {
                                next = visit(node, cursor);
                                break;
                            }
                        }
                    }
                    if (next == null) { startIndividualSearch(); return; }
                    else cursor = next;
                    continue;
                }
                if (open.isEmpty() || visited >= 4096) {
                    if (open.isEmpty() && !hot && !mob.fireImmune() && graph.encounteredMagma()) {
                        hot = true; initialized = false; best.clear(); visited = 0; graph = null;
                    } else done = true;
                    return;
                }
                Visit current = open.remove();
                usedIndividualSearch = true;
                if (current.cost > best.get(current.node.asBlockPos().asLong())) continue;
                visited++;
                if (finish(current)) return;
                int count = evaluator.getNeighbors(neighbors, current.node);
                for (int j = 0; j < count; j++) {
                    Node node = neighbors[j];
                    Visit next = visit(node, current);
                    long key = node.asBlockPos().asLong();
                    if (next.length > 96 || next.cost >= best.get(key) || !mob.isWithinRestriction(node.asBlockPos())) continue;
                    best.put(key, next.cost);
                    open.add(next);
                }
            }
        } finally { evaluator.done(); }
    }

    private void startIndividualSearch() {
        // A failed trail replay only captured its corridor. The next slice starts A* with
        // the normal navigation region so off-corridor detours remain available.
        trail = null;
        graph = null;
        initialized = false;
        open.clear();
        best.clear();
    }

    private Visit visit(Node node, Visit parent) {
        float distance = node.distanceTo(parent.node);
        float cost = parent.cost + distance + node.costMalus;
        return new Visit(node, parent, cost, parent.length + distance, cost + Math.sqrt(node.asBlockPos().distSqr(target.blockPosition())));
    }

    private boolean finish(Visit end) {
        if (end.node.asBlockPos().distSqr(target.blockPosition()) > 12) return false;
        var nodes = new ArrayList<Node>();
        for (Visit step = end; step != null; step = step.parent) nodes.add(step.node);
        Collections.reverse(nodes);
        Path route = new Path(nodes, target.blockPosition(), true);
        if (!MeleePursuitPaths.completeRouteClear(mob, route, target)) return false;
        result = route;
        done = true;
        return true;
    }
}
