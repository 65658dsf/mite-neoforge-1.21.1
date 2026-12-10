package io.github.ningmeng123.mite.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;

/** Physical step-height support for native path points. @author NingMeng123 */
final class PursuitGroundGeometry {
    private static final double EPSILON = .001D;

    private PursuitGroundGeometry() {}

    record Standing(Vec3 position, boolean footObstacle) {}

    /** The caller supplies the native below-block floor and validates the resulting full body. */
    static Standing resolve(PathfinderMob mob, BlockGetter terrain, Vec3 base) {
        AABB boxAtMob = mob.getBoundingBox();
        double dx = base.x - mob.getX(), dz = base.z - mob.getZ();
        double insetX = Math.min(EPSILON, boxAtMob.getXsize() * .25D);
        double insetZ = Math.min(EPSILON, boxAtMob.getZsize() * .25D);
        double minX = boxAtMob.minX + dx + insetX, maxX = boxAtMob.maxX + dx - insetX;
        double minZ = boxAtMob.minZ + dz + insetZ, maxZ = boxAtMob.maxZ + dz - insetZ;
        double limit = base.y + Math.max(0D, mob.maxUpStep());
        int minimumY = Mth.floor(base.y + EPSILON), maximumY = Mth.floor(limit + EPSILON);
        int minimumX = Mth.floor(minX), maximumX = Mth.floor(maxX);
        int minimumZ = Mth.floor(minZ), maximumZ = Mth.floor(maxZ);
        double standingY = base.y;
        boolean footObstacle = false;
        CollisionContext context = null;

        var position = new BlockPos.MutableBlockPos();
        // Same x-first order as betweenClosed. Most ordinary walking nodes cover just one cell.
        for (int z = minimumZ; z <= maximumZ; z++) for (int y = minimumY; y <= maximumY; y++) for (int x = minimumX; x <= maximumX; x++) {
            position.set(x, y, z);
            // Never let support probing load terrain or partially apply a missing-area result.
            if (mob.level().isOutsideBuildHeight(position) || !mob.level().hasChunkAt(position))
                return new Standing(base, false);
            var state = terrain.getBlockState(position);
            if (state.is(Blocks.AIR) || state.is(Blocks.CAVE_AIR) || state.is(Blocks.VOID_AIR)) continue;
            if (context == null) context = CollisionContext.of(mob);
            var shape = state.getCollisionShape(terrain, position, context);
            if (shape.isEmpty()) continue;
            if (shape == Shapes.block()) {
                double top = y + 1D;
                if (x + 1D > minX && x < maxX && z + 1D > minZ && z < maxZ && top > base.y + EPSILON) {
                    footObstacle = true;
                    if (top <= limit + EPSILON) standingY = Math.max(standingY, top);
                }
                continue;
            }
            for (AABB box : shape.toAabbs()) {
                double left = position.getX() + box.minX, right = position.getX() + box.maxX;
                double front = position.getZ() + box.minZ, back = position.getZ() + box.maxZ;
                if (right <= minX || left >= maxX || back <= minZ || front >= maxZ) continue;
                double top = position.getY() + box.maxY;
                if (top <= base.y + EPSILON) continue;
                footObstacle = true;
                // Higher obstacles remain obstacles; native node/jump logic decides how to pass them.
                if (top <= limit + EPSILON) standingY = Math.max(standingY, top);
            }
        }

        return new Standing(standingY > base.y + EPSILON ? new Vec3(base.x, standingY, base.z) : base,
                footObstacle);
    }
}
