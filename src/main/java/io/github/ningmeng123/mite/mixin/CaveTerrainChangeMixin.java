package io.github.ningmeng123.mite.mixin;

import io.github.ningmeng123.mite.entity.CaveSearchScheduler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observe committed edits, including explosions, pistons, commands and mining. @author NingMeng123 */
@Mixin(LevelChunk.class)
public abstract class CaveTerrainChangeMixin {
    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void mite$caveTerrainChanged(BlockPos pos, BlockState state, boolean moving, CallbackInfoReturnable<BlockState> cir) {
        if (cir.getReturnValue() != null && cir.getReturnValue() != state
                && ((LevelChunk)(Object)this).getLevel() instanceof ServerLevel level && level.getServer().isSameThread())
            CaveSearchScheduler.blockChanged(level, pos);
    }
}
