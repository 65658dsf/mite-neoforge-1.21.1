package io.github.ningmeng123.mite.entity;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap;
import java.util.function.Predicate;
import java.util.function.Consumer;
import java.lang.ref.WeakReference;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.PathType;

/** One native search's loaded-chunk and block-state snapshot. @author NingMeng123 */
final class LoadedPathNavigationRegion extends PathNavigationRegion implements SearchLocalPathTypeCache {
    private final Level sourceLevel;
    private final double borderMinX, borderMinZ, borderMaxX, borderMaxZ;
    // Native classification probes neighboring blocks repeatedly. A 4x4x4 tile shares
    // one hash entry across those reads, including in negative-coordinate caves.
    private static final long TILE_MASK = ~BlockPos.asLong(3, 3, 3);
    private static final class Tile {
        final long base;
        final BlockState[] states = new BlockState[64];
        final PathType[] rawTypes = new PathType[64];
        long observed;
        Tile(long base) { this.base = base; }
    }
    private final Long2ObjectOpenHashMap<Tile> tiles = new Long2ObjectOpenHashMap<>();
    // Adjacent classifications revisit a small cluster of tiles. Keep the backing map
    // authoritative when two far-away tiles compete for the same front-cache slot.
    private final Tile[] recentTiles = new Tile[64];
    private Tile lastTile;
    private final Long2BooleanOpenHashMap cautiousProbes = new Long2BooleanOpenHashMap();
    private Predicate<BlockPos> cautiousValidator;
    private Consumer<BlockPos> readObserver;
    private WeakReference<PathfinderMob> obstacleOwner;
    private PursuitEntityObstacles.Snapshot entityObstacles;

    LoadedPathNavigationRegion(Level level, BlockPos minimum, BlockPos maximum) {
        // The native constructor populates chunks exclusively with getChunkNow; it never loads terrain.
        super(level, minimum, maximum);
        sourceLevel = level;
        var border = level.getWorldBorder();
        borderMinX = border.getMinX(); borderMinZ = border.getMinZ();
        borderMaxX = border.getMaxX(); borderMaxZ = border.getMaxZ();
    }

    private Tile tile(long key) {
        long base = key & TILE_MASK;
        Tile tile = lastTile;
        if (tile == null || tile.base != base) {
            int slot = (17 * (BlockPos.getX(base) >> 2) + 5 * (BlockPos.getY(base) >> 2)
                    + 31 * (BlockPos.getZ(base) >> 2)) & (recentTiles.length - 1);
            tile = recentTiles[slot];
            if (tile == null || tile.base != base) {
                tile = tiles.get(base);
                if (tile == null) {
                    tile = new Tile(base);
                    tiles.put(base, tile);
                }
                recentTiles[slot] = tile;
            }
            lastTile = tile;
        }
        return tile;
    }

    private static int index(long key) {
        return (BlockPos.getX(key) & 3) << 4 | (BlockPos.getZ(key) & 3) << 2 | (BlockPos.getY(key) & 3);
    }

    @Override public BlockState getBlockState(BlockPos position) {
        if (isOutsideBuildHeight(position)) return Blocks.BEDROCK.defaultBlockState();
        int x = SectionPos.blockToSectionCoord(position.getX()) - centerX;
        int z = SectionPos.blockToSectionCoord(position.getZ()) - centerZ;
        if (x < 0 || x >= chunks.length || z < 0 || z >= chunks[x].length)
            return Blocks.BEDROCK.defaultBlockState();
        long key = position.asLong();
        int index = index(key);
        Tile tile = lastTile;
        // Native neighbor hooks read the very cell just classified. An observed cell
        // already belongs to this search's captured, loaded chunk.
        if (tile != null && tile.base == (key & TILE_MASK) && tile.states[index] != null) return tile.states[index];
        ChunkAccess chunk = chunks[x][z];
        if (chunk == null) return Blocks.BEDROCK.defaultBlockState();
        tile = tile(key);
        BlockState state = tile.states[index];
        if (state == null) {
            if (readObserver != null) readObserver.accept(position);
            state = chunk.getBlockState(position);
            tile.states[index] = state;
            tile.observed |= 1L << index;
        }
        return state;
    }

    @Override public FluidState getFluidState(BlockPos position) {
        return getBlockState(position).getFluidState();
    }

    @Override public BlockGetter getChunkForCollisions(int chunkX, int chunkZ) {
        int x = chunkX - centerX, z = chunkZ - centerZ;
        // Native collision probes otherwise read ChunkAccess directly and bypass the queried
        // states needed to validate a delayed failure. Missing-terrain semantics stay native.
        return x >= 0 && x < chunks.length && z >= 0 && z < chunks[x].length && chunks[x][z] != null
                ? this : super.getChunkForCollisions(chunkX, chunkZ);
    }

    @Override public PathType cachedRawPathType(long position) {
        return tile(position).rawTypes[index(position)];
    }

    @Override public void cacheRawPathType(long position, PathType type) {
        tile(position).rawTypes[index(position)] = type;
    }

    void cautiousValidator(Predicate<BlockPos> validator) { cautiousValidator = validator; }
    void observeReads(Consumer<BlockPos> observer) { readObserver = observer; }
    void recordCautious(BlockPos position, boolean fits) { cautiousProbes.put(position.asLong(), fits); }

    void entityObstacles(PathfinderMob mob, PursuitEntityObstacles.Snapshot snapshot) {
        obstacleOwner = new WeakReference<>(mob);
        entityObstacles = snapshot;
    }

    /** Delayed failures are reusable only while all queried terrain and captured chunks remain current. */
    boolean terrainUnchanged() {
        if (entityObstacles != null) {
            PathfinderMob owner = obstacleOwner.get();
            if (owner == null || !entityObstacles.unchanged(owner)) return false;
        }
        var border = sourceLevel.getWorldBorder();
        if (borderMinX != border.getMinX() || borderMinZ != border.getMinZ()
                || borderMaxX != border.getMaxX() || borderMaxZ != border.getMaxZ()) return false;
        for (int x = 0; x < chunks.length; ++x) for (int z = 0; z < chunks[x].length; ++z)
            if (sourceLevel.getChunkSource().getChunkNow(centerX + x, centerZ + z) != chunks[x][z]) return false;
        var pos = new BlockPos.MutableBlockPos();
        for (Tile tile : tiles.values()) {
            if (tile.observed == 0L) continue;
            int bx = BlockPos.getX(tile.base), by = BlockPos.getY(tile.base), bz = BlockPos.getZ(tile.base);
            int x = SectionPos.blockToSectionCoord(bx) - centerX;
            int z = SectionPos.blockToSectionCoord(bz) - centerZ;
            ChunkAccess chunk = chunks[x][z];
            for (long bits = tile.observed; bits != 0; bits &= bits - 1) {
                int i = Long.numberOfTrailingZeros(bits);
                BlockState state = tile.states[i];
                pos.set(bx + (i >> 4), by + (i & 3), bz + ((i >> 2) & 3));
                // Block entities can change their collision behavior without replacing BlockState.
                if (state.hasBlockEntity() || chunk == null || chunk.getBlockState(pos) != state) return false;
            }
        }
        if (cautiousValidator != null) for (var entry : cautiousProbes.long2BooleanEntrySet())
            if (cautiousValidator.test(BlockPos.of(entry.getLongKey())) != entry.getBooleanValue()) return false;
        return true;
    }
}
