package io.github.ningmeng123.mite.worldgen;

import java.util.LinkedHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Thin the yield only after all vanilla pumpkin placement rolls are accounted for. @author NingMeng123 */
public final class PumpkinPatchFeature extends Feature<NoneFeatureConfiguration> {
    public PumpkinPatchFeature() { super(NoneFeatureConfiguration.CODEC); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level = context.level();
        var random = context.random();
        var candidates = new LinkedHashSet<BlockPos>();
        var pos = new BlockPos.MutableBlockPos();
        // RandomPatchFeature uses triangular offsets with spreads of 7 horizontally and 3 vertically.
        for (int i = 0; i < 96; i++) {
            pos.setWithOffset(context.origin(), random.nextInt(8) - random.nextInt(8),
                    random.nextInt(4) - random.nextInt(4), random.nextInt(8) - random.nextInt(8));
            if (level.getBlockState(pos).is(Blocks.AIR) && level.getBlockState(pos.below()).is(Blocks.GRASS_BLOCK)
                    && level.ensureCanWrite(pos)) candidates.add(pos.immutable());
        }
        int keep = Math.round(candidates.size() * 0.7F);
        for (BlockPos candidate : candidates) {
            if (keep-- == 0) break;
            level.setBlock(candidate, Blocks.PUMPKIN.defaultBlockState(), 2);
        }
        return !candidates.isEmpty();
    }
}
