package io.github.ningmeng123.mite.entity;

import com.google.common.collect.Sets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.pathfinder.BinaryHeap;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.Target;

/** Resumable 1.21.1 ground A* for a compatibility detour. Owned by the server thread. @author NingMeng123 */
final class SlicedPursuitDetour implements AutoCloseable {
    private final MeleePursuitPaths.WalkingGraph graph;
    private final BinaryHeap open = new BinaryHeap();
    private final Node[] neighbors = new Node[32];
    private final Map<Target, BlockPos> destinations = new HashMap<>();
    private final Set<Target> reached;
    private final int maxNodes;
    private final float range;
    private Node origin;
    private int visited;
    private boolean prepared;
    private boolean stopping;
    boolean done;
    @Nullable Path result;

    SlicedPursuitDetour(MeleePursuitPaths.WalkingGraph graph, int maxNodes, float range, int targetCount) {
        this.graph = graph;
        this.maxNodes = maxNodes;
        this.range = range;
        reached = Sets.newHashSetWithExpectedSize(targetCount);
    }

    void start(Mob mob, Set<BlockPos> positions) {
        prepared = true;
        graph.nodes().prepare(graph.region(), mob);
        if (stopping) return;
        origin = graph.nodes().getStart();
        if (origin == null) {
            done = true;
            close();
            return;
        }
        for (BlockPos pos : positions) {
            if (stopping) return;
            Target target = graph.nodes().getTarget(pos.getX(), pos.getY(), pos.getZ());
            if (destinations.put(target, pos) != null) throw new IllegalStateException("Duplicate native detour target");
        }
        origin.g = 0;
        origin.h = heuristic(origin);
        origin.f = origin.h;
        open.insert(origin);
    }

    void advance(int nodeQuota, long deadline) {
        // Leave open nodes on the native heap at the node limit. The evaluator distinguishes
        // this cutoff from an exhaustive failure before a digging goal can use the result.
        for (int step = 0; step < nodeQuota && !done && !stopping && System.nanoTime() < deadline; step++) {
            if (open.isEmpty() || ++visited >= maxNodes) {
                finish();
                return;
            }
            Node node = open.pop();
            node.closed = true;
            for (Target target : destinations.keySet()) {
                if (node.distanceManhattan(target) == 0F) {
                    target.setReached();
                    reached.add(target);
                }
            }
            if (!reached.isEmpty()) {
                finish();
                return;
            }
            if (node.distanceTo(origin) >= range) continue;
            int count = graph.nodes().getNeighbors(neighbors, node);
            for (int i = 0; i < count; i++) {
                Node next = neighbors[i];
                float distance = node.distanceTo(next);
                next.walkedDistance = node.walkedDistance + distance;
                float cost = node.g + distance + next.costMalus;
                if (next.walkedDistance >= range || next.inOpenSet() && cost >= next.g) continue;
                next.cameFrom = node;
                next.g = cost;
                next.h = heuristic(next) * 1.5F;
                if (next.inOpenSet()) open.changeCost(next, next.g + next.h);
                else {
                    next.f = next.g + next.h;
                    open.insert(next);
                }
            }
        }
    }

    private float heuristic(Node node) {
        float best = Float.MAX_VALUE;
        for (Target target : destinations.keySet()) {
            float distance = node.distanceTo(target);
            target.updateBest(distance, node);
            best = Math.min(best, distance);
        }
        return best;
    }

    private void finish() {
        boolean success = !reached.isEmpty();
        Comparator<Path> order = success ? Comparator.comparingInt(Path::getNodeCount)
                : Comparator.comparingDouble(Path::getDistToTarget).thenComparingInt(Path::getNodeCount);
        for (Target target : success ? reached : destinations.keySet()) {
            var nodes = new ArrayList<Node>();
            for (Node node = target.getBestNode(); node != null; node = node.cameFrom) nodes.add(node);
            Collections.reverse(nodes);
            Path path = new Path(nodes, destinations.get(target), success);
            if (result == null || order.compare(path, result) < 0) result = path;
        }
        done = true;
        close();
    }

    void requestStop() { stopping = true; }

    @Override public void close() {
        if (prepared) {
            prepared = false;
            graph.nodes().done();
        }
    }
}
