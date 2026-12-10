package io.github.ningmeng123.mite.mixin.client;

import io.github.ningmeng123.mite.client.PursuitHintClient;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Mining or placing a block invalidates the nearby client's reusable search. @author NingMeng123 */
@Mixin(LevelChunk.class)
public abstract class ClientPursuitTerrainMixin {
    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void mite$invalidateClientPursuit(BlockPos pos, BlockState state, boolean moving, CallbackInfoReturnable<BlockState> cir) {
        var level = ((LevelChunk)(Object)this).getLevel();
        if (level.isClientSide() && cir.getReturnValue() != null && cir.getReturnValue() != state)
            PursuitHintClient.blockChanged(level, pos);
    }
}
