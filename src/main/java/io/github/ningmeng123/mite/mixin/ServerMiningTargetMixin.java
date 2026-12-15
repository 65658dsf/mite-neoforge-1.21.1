package io.github.ningmeng123.mite.mixin;

import io.github.ningmeng123.mite.mining.MiningProgress;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.level.block.state.BlockState;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Bind STOP and delayed completion to the block that actually received START. @author NingMeng123 */
@Mixin(ServerPlayerGameMode.class)
public abstract class ServerMiningTargetMixin {
    @Shadow @Final protected ServerPlayer player;
    @Shadow protected ServerLevel level;
    @Shadow private boolean isDestroyingBlock;
    @Shadow private BlockPos destroyPos;
    @Shadow private boolean hasDelayedDestroy;
    @Shadow private BlockPos delayedDestroyPos;
    @Unique private BlockState mite$startedBlock;
    @Unique private BlockState mite$delayedBlock;

    @Inject(method = "handleBlockBreakAction", at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD,
            target = "Lnet/minecraft/server/level/ServerPlayerGameMode;destroyProgressStart:I"))
    private void mite$beginDig(BlockPos pos, Action action, Direction face, int height, int sequence, CallbackInfo ci) {
        if (isDestroyingBlock) {
            isDestroyingBlock = false;
            mite$resetDig(destroyPos);
        }
        if (hasDelayedDestroy && pos.equals(delayedDestroyPos)) hasDelayedDestroy = false;
        mite$startedBlock = level.getBlockState(pos);
    }

    @Inject(method = "handleBlockBreakAction", at = @At("HEAD"), cancellable = true)
    private void mite$validateDig(BlockPos pos, Action action, Direction face, int height, int sequence, CallbackInfo ci) {
        if (action == Action.ABORT_DESTROY_BLOCK) {
            if (hasDelayedDestroy && pos.equals(delayedDestroyPos)) {
                hasDelayedDestroy = false;
                mite$resetDig(pos);
            }
            if (isDestroyingBlock && !pos.equals(destroyPos)) ci.cancel();
        } else if (action == Action.STOP_DESTROY_BLOCK) {
            // Native STOP checks only the last position, which survives both ABORT and a successful break.
            if (!isDestroyingBlock || !pos.equals(destroyPos)) {
                mite$resync(pos);
                ci.cancel();
            } else if (!MiningProgress.sameTarget(mite$startedBlock, level.getBlockState(pos))) {
                isDestroyingBlock = false;
                mite$resetDig(pos);
                ci.cancel();
            }
        }
    }

    @Inject(method = "handleBlockBreakAction", at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD,
            target = "Lnet/minecraft/server/level/ServerPlayerGameMode;delayedDestroyPos:Lnet/minecraft/core/BlockPos;"))
    private void mite$rememberDelayedTarget(BlockPos pos, Action action, Direction face, int height, int sequence, CallbackInfo ci) {
        mite$delayedBlock = mite$startedBlock;
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void mite$checkTargets(CallbackInfo ci) {
        if (isDestroyingBlock && !MiningProgress.sameTarget(mite$startedBlock, level.getBlockState(destroyPos))) {
            isDestroyingBlock = false;
            mite$resetDig(destroyPos);
        }
        if (hasDelayedDestroy && !MiningProgress.sameTarget(mite$delayedBlock, level.getBlockState(delayedDestroyPos))) {
            hasDelayedDestroy = false;
            mite$resetDig(delayedDestroyPos);
        }
    }

    @Unique private void mite$resetDig(BlockPos pos) {
        level.destroyBlockProgress(player.getId(), pos, -1);
        mite$resync(pos);
    }

    @Unique private void mite$resync(BlockPos pos) {
        if (player.canInteractWithBlock(pos, 1D) && level.hasChunkAt(pos))
            player.connection.send(new ClientboundBlockUpdatePacket(level, pos));
    }
}
