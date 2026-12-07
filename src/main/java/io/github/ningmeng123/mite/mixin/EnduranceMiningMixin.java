package io.github.ningmeng123.mite.mixin;

import io.github.ningmeng123.mite.enchantment.EnduranceActions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Charge a fixed mining fee when the server successfully removes a block. @author NingMeng123 */
@Mixin(ServerPlayerGameMode.class)
public abstract class EnduranceMiningMixin {
    @Shadow @Final protected ServerPlayer player;

    @Inject(method = "removeBlock", at = @At("RETURN"))
    private void mite$chargeCompletedMining(BlockPos pos, BlockState state, boolean canHarvest, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && !state.isAir()) EnduranceActions.mining(player);
    }
}
