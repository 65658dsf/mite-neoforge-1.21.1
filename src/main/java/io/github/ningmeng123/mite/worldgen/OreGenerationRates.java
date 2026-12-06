package io.github.ningmeng123.mite.worldgen;

import io.github.ningmeng123.mite.rules.R196OreRules;
import io.github.ningmeng123.mite.rules.R196OreRules.Dimension;
import io.github.ningmeng123.mite.rules.R196OreRules.Kind;
import java.util.List;
import java.util.Random;
import java.util.function.DoubleSupplier;

/** Scale new vein attempts, retaining fractional rates and the default random sequence. @author NingMeng123 */
final class OreGenerationRates {
    private OreGenerationRates() {}

    record Batch(double candidates, boolean stone, boolean deepslate) {}

    static int defaultOriginY(Kind kind, Dimension dimension, Random random) {
        // Full-height underworld ores can start on every modern layer, including cavern walls.
        // Adamantium keeps its restricted source band. Metal vein sizes still depend on depth.
        if (dimension == Dimension.UNDERWORLD && R196OreRules.hasDeepslateOre(kind) && kind != Kind.ADAMANTIUM)
            return random.nextInt(ModernUnderworldTerrain.MIN_Y, ModernUnderworldTerrain.MAX_Y_EXCLUSIVE);
        return R196OreRules.modernY(dimension, R196OreRules.randomHeight(kind, dimension, random));
    }

    static int legacyVeinHeight(Kind kind, Dimension dimension, int y) {
        int legacyY = switch (dimension) {
            case UNDERWORLD -> ModernUnderworldTerrain.toLegacyY(y);
            case OVERWORLD -> y <= 64 ? Math.floorDiv(y + 64, 2) : y;
            case NETHER -> y;
        };
        return Math.clamp(legacyY, R196OreRules.minHeight(kind, dimension), R196OreRules.maxHeight(kind, dimension));
    }

    /** Equal rates share the original batch; only their difference gets a substrate-restricted batch. */
    static List<Batch> batches(double baseCandidates, double stoneMultiplier, double deepslateMultiplier) {
        double shared = Math.min(stoneMultiplier, deepslateMultiplier);
        Batch common = new Batch(baseCandidates * shared, true, true);
        if (stoneMultiplier == deepslateMultiplier) return List.of(common);
        Batch extra = new Batch(baseCandidates * Math.abs(stoneMultiplier - deepslateMultiplier),
                stoneMultiplier > deepslateMultiplier, deepslateMultiplier > stoneMultiplier);
        return shared == 0D ? List.of(extra) : List.of(common, extra);
    }

    /** Integral counts consume no extra random draw; baseCount=1 also accepts actual configured counts. */
    static int scaleCandidates(int baseCount, double multiplier, Random random) {
        return scaleCandidates(baseCount, multiplier, random::nextDouble);
    }

    static int scaleCandidates(int baseCount, double multiplier, DoubleSupplier nextDouble) {
        double scaled = baseCount * multiplier;
        int whole = (int)scaled;
        double remainder = scaled - whole;
        return whole + (remainder > 0.0D && nextDouble.getAsDouble() < remainder ? 1 : 0);
    }

    /** Preserve the generator's original integer roll at its default probability, including its seed sequence. */
    static boolean passesChance(double chance, R196OreRules.Dimension dimension, Random random) {
        if (!Double.isFinite(chance) || chance < 0D || chance > 1D)
            throw new IllegalArgumentException("Candidate pass chance must be a finite fraction from 0 to 1");
        if (chance == 0D) return false;
        if (chance == 1D) return true;
        if (chance == R196OreRules.candidateChance(dimension))
            return random.nextInt(R196OreRules.candidateRarity(dimension)) == 0;
        return random.nextDouble() < chance;
    }
}
