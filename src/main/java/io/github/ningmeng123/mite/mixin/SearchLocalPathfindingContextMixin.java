package io.github.ningmeng123.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.ningmeng123.mite.entity.SearchLocalPathTypeCache;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.pathfinder.PathTypeCache;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Choose the snapshot cache before the native neighbor loop. @author NingMeng123 */
@Mixin(PathfindingContext.class)
public abstract class SearchLocalPathfindingContextMixin {
    @ModifyExpressionValue(method = "<init>", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;getPathTypeCache()Lnet/minecraft/world/level/pathfinder/PathTypeCache;"))
    private PathTypeCache mite$selectTerrainCache(PathTypeCache original, @Local(argsOnly = true) CollisionGetter terrain) {
        return SearchLocalPathTypeCache.forContext(terrain, original);
    }
}
