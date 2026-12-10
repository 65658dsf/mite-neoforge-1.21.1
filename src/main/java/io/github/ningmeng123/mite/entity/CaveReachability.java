package io.github.ningmeng123.mite.entity;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;

/**
 * Player-centred, optimistic connectivity. A passable cell is only a candidate;
 * the mob-specific walking evaluator proves each edge and the attack endpoint.
 * @author NingMeng123
 */
final class CaveReachability {
    private static final Direction[] EDGES = {Direction.NORTH, Direction.SOUTH, Direction.WEST,
            Direction.EAST, Direction.DOWN, Direction.UP};
    private static final byte BLOCKED = -1, ROOT = 7;
    private static final int RADIUS = HostileAiRange.HALF_EXTENT + 8, NODE_LIMIT = 4096;
    final ServerLevel level;
    final BlockPos goal;
    final LongOpenHashSet sections = new LongOpenHashSet();
    private final LongOpenHashSet nativeReads = new LongOpenHashSet();
    private final CaveSearchScheduler.State owner;
    private final Long2ByteOpenHashMap cells = new Long2ByteOpenHashMap();
    private final LongArrayFIFOQueue frontier = new LongArrayFIFOQueue();
    private final Long2ObjectOpenHashMap<LevelChunk> chunks = new Long2ObjectOpenHashMap<>();
    private final LongOpenHashSet changes = new LongOpenHashSet();
    private boolean started, boundary, reset, endpointsChecked, otherEndpoints;
    private int expanded, seedIndex;
    long revision, resetCount;

    CaveReachability(CaveSearchScheduler.State owner, ServerLevel level, BlockPos goal) {
        this.owner = owner; this.level = level; this.goal = goal;
    }

    private void watch(BlockPos pos) {
        long section = SectionPos.asLong(pos);
        if (sections.add(section)) owner.watch(this, section);
    }

    void watchNative(BlockPos pos) {
        watch(pos);
        nativeReads.add(pos.asLong());
    }

    void changed(BlockPos pos) {
        long key = pos.asLong();
        boolean observed = cells.containsKey(key);
        if (!observed && !nativeReads.contains(key)) return;
        if (changes.isEmpty() && !reset) revision++;
        changes.add(key);
        if (goal.distSqr(pos) <= 12) seedIndex = 0;
        endpointsChecked = false;
    }

    void chunkChanged() { if (!reset) revision++; reset = true; }

    boolean dirty() { return reset || !changes.isEmpty(); }

    private boolean open(BlockPos pos) {
        watch(pos);
        if (level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos)) return false;
        int x = pos.getX() >> 4, z = pos.getZ() >> 4;
        long key = ChunkPos.asLong(x, z);
        LevelChunk chunk = chunks.get(key);
        if (chunk == null && !chunks.containsKey(key)) {
            chunk = level.getChunkSource().getChunkNow(x, z);
            chunks.put(key, chunk);
        }
        if (chunk == null) { boundary = true; return false; }
        return !chunk.getBlockState(pos).isCollisionShapeFullBlock(level, pos);
    }

    private boolean inSearchArea(BlockPos pos) {
        return HostileAiRange.withinCube(pos.getX()-goal.getX(), pos.getY()-goal.getY(), pos.getZ()-goal.getZ(), RADIUS);
    }

    private void repair(long key) {
        byte old = cells.get(key);
        if (old == 0) return;
        BlockPos pos = BlockPos.of(key);
        if (old > 0) {
            if (!open(pos)) reset = true;
        } else if (open(pos)) {
            cells.remove(key);
            if (!inSearchArea(pos)) { boundary = true; return; }
            if (pos.equals(goal)) { started = false; return; }
            for (int i = 0; i < EDGES.length; i++) {
                if (cells.get(pos.relative(EDGES[i]).asLong()) <= 0) continue;
                cells.put(key, (byte)(i + 1));
                frontier.enqueue(key);
                break;
            }
        }
    }

    void advance(PathfinderMob mob, LivingEntity target, BlockPos start, int quota, long deadline) {
        // Reconnect newly opened boundary cells to the existing tree. Closing a passage
        // rebuilds only this player's affected tree, since it can disconnect a whole branch.
        var pending = changes.iterator();
        while (!reset && pending.hasNext() && quota > 0 && System.nanoTime() < deadline) {
            long key = pending.nextLong();
            pending.remove();
            repair(key);
            quota--;
        }
        if (reset) {
            cells.clear(); frontier.clear(); changes.clear(); nativeReads.clear(); chunks.clear();
            started = boundary = reset = endpointsChecked = otherEndpoints = false;
            expanded = seedIndex = 0; resetCount++;
        }
        if (!changes.isEmpty()) return;
        if (!started) {
            started = true;
            if (open(goal)) { cells.put(goal.asLong(), ROOT); frontier.enqueue(goal.asLong()); }
            else cells.put(goal.asLong(), BLOCKED);
        }
        // Seed possible attack positions as well as the player's feet (e.g. at a ledge).
        // Each mob still proves that its own equipment, body and reach permit the endpoint.
        while (seedIndex < 100 && quota > 0 && System.nanoTime() < deadline) {
            int index = seedIndex++;
            BlockPos pos = goal.offset(index % 5 - 2, index / 25 - 2, index / 5 % 5 - 2);
            if (pos.distSqr(goal) > 5 || cells.get(pos.asLong()) == ROOT) continue;
            quota--;
            if (!open(pos)) { cells.put(pos.asLong(), BLOCKED); continue; }
            if (MeleePursuitPaths.caveAttackPosition(mob, target, pos)) {
                cells.put(pos.asLong(), ROOT); frontier.enqueue(pos.asLong());
            }
        }
        if (seedIndex < 100) return;
        while (!reached(start) && !finished() && quota-- > 0 && System.nanoTime() < deadline) {
            BlockPos current = BlockPos.of(frontier.dequeueLong());
            expanded++;
            for (int i = 0; i < EDGES.length; i++) {
                BlockPos next = current.relative(EDGES[i]);
                long key = next.asLong();
                if (cells.containsKey(key)) continue;
                if (!open(next)) { cells.put(key, BLOCKED); continue; }
                if (!inSearchArea(next)) { boundary = true; continue; }
                cells.put(key, (byte)((i ^ 1) + 1));
                frontier.enqueue(key);
            }
        }
    }

    boolean reached(BlockPos start) { return cells.get(start.asLong()) > 0; }
    boolean finished() { return started && seedIndex == 100 && (frontier.isEmpty() || expanded >= NODE_LIMIT); }

    boolean sealed() {
        if (dirty() || !finished() || boundary || !frontier.isEmpty() || !reached(goal)) return false;
        if (!endpointsChecked) {
            otherEndpoints = false;
            // A player on a ledge or inside a non-walkable cell can be attacked from a
            // different component. An inconclusive broad-phase result goes to native A*.
            for (BlockPos pos : BlockPos.betweenClosed(goal.offset(-2, -2, -2), goal.offset(2, 1, 2))) {
                if (!reached(pos) && open(pos)) { otherEndpoints = true; break; }
                if (!cells.containsKey(pos.asLong())) cells.put(pos.asLong(), BLOCKED);
            }
            endpointsChecked = true;
        }
        return !otherEndpoints && !boundary;
    }

    List<BlockPos> trail(BlockPos start) {
        List<BlockPos> result = new ArrayList<>();
        BlockPos pos = start;
        for (int i = 0; i <= 96; i++) {
            byte parent = cells.get(pos.asLong());
            if (parent <= 0) break;
            result.add(pos);
            if (parent == ROOT) return result;
            pos = pos.relative(EDGES[parent - 1]);
        }
        return List.of();
    }
}
