package io.github.ningmeng123.mite.mixin.client;

import io.github.ningmeng123.mite.mining.MiningProgress;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A held click can continue only a live dig, including after an instant break. @author NingMeng123 */
@Mixin(MultiPlayerGameMode.class)
public abstract class ClientMiningTargetMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow private boolean isDestroying;
    @Shadow private BlockPos destroyBlockPos;
    @Shadow private float destroyProgress;
    @Shadow private float destroyTicks;
    @Unique private BlockState mite$startedBlock;

    @Inject(method = "sameDestroyTarget", at = @At("HEAD"), cancellable = true)
    private void mite$requireLiveTarget(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (!isDestroying || !pos.equals(destroyBlockPos)
                || !MiningProgress.sameTarget(mite$startedBlock, minecraft.level.getBlockState(pos))) cir.setReturnValue(false);
    }

    // Vanilla sends ABORT here but only resets the fields if the *next* block takes time to break.
    @Inject(method = "startDestroyBlock", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;send(Lnet/minecraft/network/protocol/Packet;)V"))
    private void mite$clearAbortedDig(BlockPos pos, Direction face, CallbackInfoReturnable<Boolean> cir) {
        minecraft.level.destroyBlockProgress(minecraft.player.getId(), destroyBlockPos, -1);
        isDestroying = false;
        destroyProgress = 0F;
        destroyTicks = 0F;
    }

    @Inject(method = "startDestroyBlock", at = @At("RETURN"))
    private void mite$rememberTarget(BlockPos pos, Direction face, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && isDestroying && pos.equals(destroyBlockPos)) {
            destroyBlockPos = pos.immutable();
            mite$startedBlock = minecraft.level.getBlockState(pos);
        }
    }
}
