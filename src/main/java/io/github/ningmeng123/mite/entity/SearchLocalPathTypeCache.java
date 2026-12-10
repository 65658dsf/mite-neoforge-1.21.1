package io.github.ningmeng123.mite.entity;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathTypeCache;

/** Opt-in raw classifications owned by one synchronous path search's terrain view. @author NingMeng123 */
public interface SearchLocalPathTypeCache {
    /** Bind once per native context. The shared dispatcher stores no terrain or classification results. */
    static PathTypeCache forContext(BlockGetter terrain, PathTypeCache nativeCache) {
        if (terrain instanceof SearchLocalPathTypeCache && nativeCache != null && nativeCache.getClass() == PathTypeCache.class)
            return LocalContextCache.INSTANCE;
        return nativeCache;
    }

    @Nullable PathType cachedRawPathType(long position);

    void cacheRawPathType(long position, PathType type);

    default PathType classify(BlockGetter terrain, BlockPos pos) {
        long key = pos.asLong();
        PathType type = cachedRawPathType(key);
        if (type == null) {
            // A world-cache hit would hide the reads made by the block/fluid hooks. All
            // dependencies of a delayed result must be observed through its own terrain.
            type = CachedWalkNodeEvaluator.classifyRaw(terrain, pos);
            cacheRawPathType(key, type);
        }
        return type;
    }
}

final class LocalContextCache extends PathTypeCache {
    static final LocalContextCache INSTANCE = new LocalContextCache();

    private LocalContextCache() {}

    @Override public PathType getOrCompute(BlockGetter terrain, BlockPos position) {
        return terrain instanceof SearchLocalPathTypeCache local ? local.classify(terrain, position)
                : CachedWalkNodeEvaluator.classifyRaw(terrain, position);
    }
}
