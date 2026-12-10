package io.github.ningmeng123.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import java.util.function.IntUnaryOperator;
import net.minecraft.util.BitStorage;
import net.minecraft.util.SimpleBitStorage;
import net.minecraft.util.ZeroBitStorage;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Avoids repeating identical palette conversions inside one locked native save. @author NingMeng123 */
@Mixin(PalettedContainer.class)
public abstract class ChunkPalettePackingMixin {
    @WrapOperation(method = "pack", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/BitStorage;getBits()I"))
    private int mite$packingBits(BitStorage storage, Operation<Integer> original,
            @Local(argsOnly = true) PalettedContainer.Strategy strategy, @Share("packingBits") LocalIntRef observed) {
        int bits = original.call(storage);
        boolean standard = strategy == PalettedContainer.Strategy.SECTION_STATES || strategy == PalettedContainer.Strategy.SECTION_BIOMES;
        boolean nativeStorage = bits == 0 ? storage.getClass() == ZeroBitStorage.class : storage.getClass() == SimpleBitStorage.class;
        observed.set(standard && nativeStorage && storage.getSize() == strategy.size() ? bits : -1);
        return bits;
    }

    @ModifyExpressionValue(method = "pack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/chunk/PalettedContainer$Strategy;size()I"))
    private int mite$uniformScratchSize(int size, @Share("packingBits") LocalIntRef bits) {
        // The native encoder emits only a palette entry and no storage for a uniform section.
        return bits.get() == 0 ? 1 : size;
    }

    @WrapOperation(method = "pack", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/BitStorage;unpack([I)V"))
    private void mite$unpackMixedSection(BitStorage storage, int[] output, Operation<Void> original,
            @Share("packingBits") LocalIntRef bits) {
        if (bits.get() != 0) original.call(storage, output);
    }

    @ModifyArg(method = "pack", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/level/chunk/PalettedContainer;swapPalette([ILjava/util/function/IntUnaryOperator;)V"), index = 1)
    private IntUnaryOperator mite$reuseLocalIds(IntUnaryOperator nativeId, @Share("packingBits") LocalIntRef observed) {
        int bits = observed.get();
        if (bits < 1 || bits > 8) return nativeId;
        int[] assigned = new int[1 << bits];
        // First encounters still invoke nativeId in storage order. Later occurrences of the
        // same local ID necessarily encode the same entry while the container is acquired.
        return localId -> {
            int encoded = assigned[localId];
            if (encoded == 0) assigned[localId] = encoded = nativeId.applyAsInt(localId) + 1;
            return encoded - 1;
        };
    }
}
