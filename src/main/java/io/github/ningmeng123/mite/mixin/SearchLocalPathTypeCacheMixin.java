package io.github.ningmeng123.mite.mixin;

import io.github.ningmeng123.mite.entity.SearchLocalPathTypeCache;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathTypeCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Prevents native direct-map collisions from reclassifying one search's same terrain. @author NingMeng123 */
@Mixin(PathTypeCache.class)
public abstract class SearchLocalPathTypeCacheMixin {
    @Inject(method = "getOrCompute", at = @At("HEAD"), cancellable = true)
    private void mite$reuseSearchClassification(BlockGetter level, BlockPos position, CallbackInfoReturnable<PathType> cir) {
        // Direct callers can also ask the world's native cache about a snapshot.
        if (level instanceof SearchLocalPathTypeCache cache) cir.setReturnValue(cache.classify(level, position));
    }
}
