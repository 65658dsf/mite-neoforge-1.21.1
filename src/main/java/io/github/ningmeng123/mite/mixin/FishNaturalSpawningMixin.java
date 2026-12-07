package io.github.ningmeng123.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import io.github.ningmeng123.mite.rules.R196SpawnRules;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Reduce natural fish recruitment while retaining native biome selection and population accounting. @author NingMeng123 */
@Mixin(NaturalSpawner.class)
public abstract class FishNaturalSpawningMixin {
    @Unique private static final String POSITION_PASS = "spawnCategoryForPosition(Lnet/minecraft/world/entity/MobCategory;"
            + "Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/core/BlockPos;"
            + "Lnet/minecraft/world/level/NaturalSpawner$SpawnPredicate;Lnet/minecraft/world/level/NaturalSpawner$AfterSpawnCallback;)V";

    @Inject(method = "spawnCategoryForChunk", at = @At("HEAD"), cancellable = true)
    private static void mite$alternateFishPasses(MobCategory category, ServerLevel level, LevelChunk chunk,
            NaturalSpawner.SpawnPredicate predicate, NaturalSpawner.AfterSpawnCallback afterSpawn, CallbackInfo ci) {
        ChunkPos pos = chunk.getPos();
        if (category == MobCategory.WATER_AMBIENT && ((level.getGameTime() + pos.x + pos.z) & 1L) != 0) ci.cancel();
    }

    @ModifyExpressionValue(method = POSITION_PASS,
            slice = @Slice(from = @At(value = "FIELD",
            target = "Lnet/minecraft/world/level/biome/MobSpawnSettings$SpawnerData;minCount:I", ordinal = 0)),
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/RandomSource;nextInt(I)I", ordinal = 0))
    private static int mite$halveFishSchool(int offset, MobCategory category, ServerLevel level,
            @Local MobSpawnSettings.SpawnerData school, @Share("emptySchool") LocalBooleanRef emptySchool) {
        if (category != MobCategory.WATER_AMBIENT) return offset;
        // Vanilla adds the biome's minimum to this random offset to obtain the group size.
        int size = R196SpawnRules.halfFishGroup(school.minCount + offset, level.random.nextBoolean());
        emptySchool.set(size == 0);
        return size - school.minCount;
    }

    // Vanilla rolls the group size inside the first placement iteration. A zero roll must skip that placement too.
    @ModifyExpressionValue(method = POSITION_PASS, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/NaturalSpawner;isValidSpawnPostitionForType(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/MobCategory;Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/world/level/chunk/ChunkGenerator;Lnet/minecraft/world/level/biome/MobSpawnSettings$SpawnerData;Lnet/minecraft/core/BlockPos$MutableBlockPos;D)Z"))
    private static boolean mite$skipEmptyFishSchool(boolean valid, @Share("emptySchool") LocalBooleanRef emptySchool) {
        return valid && !emptySchool.get();
    }

    // Several biome groups can spawn at the same position. Round their shared cluster limit once per pass.
    @ModifyExpressionValue(method = POSITION_PASS, at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/event/EventHooks;getMaxSpawnClusterSize(Lnet/minecraft/world/entity/Mob;)I"))
    private static int mite$halveFishCluster(int limit, MobCategory category, ServerLevel level,
            @Share("clusterRounding") LocalIntRef rounding) {
        if (category != MobCategory.WATER_AMBIENT) return limit;
        if (rounding.get() == 0) rounding.set(level.random.nextBoolean() ? 1 : -1);
        return R196SpawnRules.halfFishGroup(limit, rounding.get() > 0);
    }

    @Mixin(MobCategory.class)
    public abstract static class CategoryCap {
        @ModifyReturnValue(method = "getMaxInstancesPerChunk", at = @At("RETURN"))
        private int mite$halveFishAllowance(int limit) {
            return (Object)this == MobCategory.WATER_AMBIENT ? limit / 2 : limit;
        }
    }

    @Mixin(NaturalSpawner.SpawnState.class)
    public abstract static class SpawnState {
        @Shadow abstract boolean canSpawnForCategory(MobCategory category, ChunkPos pos);

        @Inject(method = "canSpawn", at = @At("HEAD"), cancellable = true)
        private void mite$checkRemainingFishSlots(EntityType<?> type, BlockPos pos, ChunkAccess chunk, CallbackInfoReturnable<Boolean> ci) {
            if (type.getCategory() == MobCategory.WATER_AMBIENT && !canSpawnForCategory(MobCategory.WATER_AMBIENT, chunk.getPos())) {
                ci.setReturnValue(false);
            }
        }
    }
}
