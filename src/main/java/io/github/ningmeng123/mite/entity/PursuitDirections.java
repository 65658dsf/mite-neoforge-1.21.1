package io.github.ningmeng123.mite.entity;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;

/** Reverse Dijkstra for a group, or directed A* for one continuing pursuit. @author NingMeng123 */
public final class PursuitDirections {
    public static final int RADIUS = 30, MAX_STEPS = 96;
    private static final int[] DX = {1, -1, 0, 0, 1, 1, -1, -1};
    private static final int[] DZ = {0, 0, 1, -1, 1, -1, 1, -1};
    private final BlockPos goal, singleStart;
    private final double radiusSquared;
    private final Predicate<BlockPos> standable;
    private final Set<BlockPos> remaining;
    private final Long2ByteOpenHashMap cells = new Long2ByteOpenHashMap(), directions = new Long2ByteOpenHashMap();
    private final Long2IntOpenHashMap costs = new Long2IntOpenHashMap();
    private final LongOpenHashSet settled = new LongOpenHashSet();
    private record Visit(BlockPos pos, int cost, int priority) {}
    private final PriorityQueue<Visit> fringe = new PriorityQueue<>(Comparator.comparingInt(Visit::priority));
    private int expanded;

    public PursuitDirections(BlockPos goal, Set<BlockPos> starts, boolean extended, Predicate<BlockPos> standable) {
        this.goal = goal;
        this.standable = standable;
        remaining = new HashSet<>(starts);
        if (extended && starts.size() != 1) throw new IllegalArgumentException("An extension belongs to one pursuer");
        singleStart = extended ? starts.iterator().next() : null;
        double radius = extended ? Math.min(MAX_STEPS, Math.ceil(Math.sqrt(goal.distSqr(singleStart))) + 4) : RADIUS;
        radiusSquared = radius * radius;
        costs.defaultReturnValue(Integer.MAX_VALUE);
        if (open(goal)) seed(goal);
        else {
            // A miner on a partial block or a ledge can still be hit from the adjacent floor.
            // The server checks actual attack reach and all walking edges before accepting it.
            for (int dy = -1; dy <= 1; dy++) {
                BlockPos center = goal.offset(0, dy, 0);
                if (dy != 0 && open(center)) seed(center);
                for (int i = 0; i < 4; i++) {
                    BlockPos beside = center.offset(DX[i], 0, DZ[i]);
                    if (open(beside)) seed(beside);
                }
            }
        }
    }

    /** Continue the same player-centered Dijkstra frontier for a new batch of normal pursuers. */
    public void seek(Set<BlockPos> starts) {
        if (singleStart != null) throw new IllegalStateException("An individual extension cannot change pursuers");
        remaining.clear();
        for (BlockPos start : starts) if (!settled.contains(start.asLong())) remaining.add(start);
    }

    public boolean hasRoute(BlockPos start) {
        return settled.contains(start.asLong()) && directions.containsKey(start.asLong());
    }

    private void seed(BlockPos position) {
        costs.put(position.asLong(), 0);
        fringe.add(new Visit(position, 0, estimate(position)));
    }

    private boolean open(BlockPos pos) {
        if (goal.distSqr(pos) > radiusSquared) return false;
        long key = pos.asLong();
        byte value = cells.get(key);
        if (value != 0) return value > 0;
        boolean passable = standable.test(pos);
        cells.put(key, (byte)(passable ? 1 : -1));
        return passable;
    }

    /** The heuristic is a lower bound on the remaining horizontal travel cost. */
    private int estimate(BlockPos pos) {
        if (singleStart == null) return 0;
        int x = Math.abs(pos.getX() - singleStart.getX()), z = Math.abs(pos.getZ() - singleStart.getZ());
        return 10 * Math.max(x, z) + 4 * Math.min(x, z);
    }

    public boolean advance(int visits, long deadlineNanos) {
        while (!remaining.isEmpty() && !fringe.isEmpty() && expanded < 5000) {
            if (visits-- <= 0 || System.nanoTime() >= deadlineNanos) return false;
            Visit current = fringe.remove();
            BlockPos pos = current.pos();
            if (current.cost() != costs.get(pos.asLong())) continue;
            expanded++;
            settled.add(pos.asLong());
            remaining.remove(pos);
            for (int dir = 0; dir < DX.length; dir++) {
                boolean diagonal = dir >= 4;
                if (diagonal && (!open(pos.offset(-DX[dir], 0, 0)) || !open(pos.offset(0, 0, -DZ[dir])))) continue;
                // A predecessor can drop two blocks towards the player but only climb one.
                for (int dy = diagonal ? 0 : -2; dy <= (diagonal ? 0 : 1); dy++) {
                    BlockPos predecessor = pos.offset(-DX[dir], -dy, -DZ[dir]);
                    int cost = current.cost() + (diagonal ? 14 : 10) + Math.abs(dy) * 4;
                    if (cost >= costs.get(predecessor.asLong()) || !open(predecessor)) continue;
                    costs.put(predecessor.asLong(), cost);
                    directions.put(predecessor.asLong(), (byte)(1 + (dy + 2) * 8 + dir));
                    fringe.add(new Visit(predecessor, cost, cost + estimate(predecessor)));
                }
            }
        }
        return true;
    }

    public byte[] steps(BlockPos start) {
        if (!hasRoute(start)) return new byte[0];
        byte[] result = new byte[MAX_STEPS];
        BlockPos pos = start;
        for (int i = 0; i < result.length; i++) {
            if (costs.get(pos.asLong()) == 0) return Arrays.copyOf(result, i);
            result[i] = directions.get(pos.asLong());
            if (result[i] == 0) return new byte[0];
            pos = step(pos, result[i]);
        }
        return costs.get(pos.asLong()) == 0 ? result : new byte[0];
    }

    private static BlockPos step(BlockPos pos, byte move) {
        int code = move - 1;
        int dir = code % 8;
        return pos.offset(DX[dir], code / 8 - 2, DZ[dir]);
    }

    public static List<BlockPos> decode(BlockPos start, byte[] steps, BlockPos goal, boolean extended) {
        if (steps.length == 0 || steps.length > MAX_STEPS || steps.length > 2 * start.distManhattan(goal) + 4)
            return List.of();
        double radius = extended ? Math.min(MAX_STEPS, Math.ceil(Math.sqrt(start.distSqr(goal))) + 4) : RADIUS;
        if (start.distSqr(goal) > radius * radius) return List.of();
        var path = new ArrayList<BlockPos>(steps.length + 1);
        var seen = new HashSet<BlockPos>();
        BlockPos pos = start;
        path.add(pos); seen.add(pos);
        for (byte move : steps) {
            int code = move - 1;
            if (code < 0 || code >= 32 || code % 8 >= 4 && code / 8 != 2) return List.of();
            pos = step(pos, move);
            if (pos.distSqr(goal) > radius * radius || !seen.add(pos)) return List.of();
            path.add(pos);
        }
        int horizontal = Math.abs(pos.getX() - goal.getX()) + Math.abs(pos.getZ() - goal.getZ());
        return horizontal <= 1 && Math.abs(pos.getY() - goal.getY()) <= 1 ? path : List.of();
    }
}
