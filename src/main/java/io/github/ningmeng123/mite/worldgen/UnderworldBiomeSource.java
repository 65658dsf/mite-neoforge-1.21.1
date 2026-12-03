package io.github.ningmeng123.mite.worldgen;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.resources.RegistryOps;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

/** Seeded Deep Dark pockets in the dry part of the underworld cavern. @author NingMeng123 */
public final class UnderworldBiomeSource extends BiomeSource {
    public static final MapCodec<UnderworldBiomeSource> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Biome.CODEC.fieldOf("biome").forGetter(source -> source.base),
            RegistryOps.retrieveElement(Biomes.DEEP_DARK)
    ).apply(instance, UnderworldBiomeSource::new));
    public static final int CITY_ANCHOR_Y = 184;
    private final Holder<Biome> base;
    private final Holder<Biome> deepDark;
    private volatile NormalNoise regions;

    private UnderworldBiomeSource(Holder<Biome> base, Holder<Biome> deepDark) {
        this.base = base;
        this.deepDark = deepDark;
    }

    void initialize(long seed) {
        regions = NormalNoise.create(RandomSource.create(seed ^ 0x444545504441524BL), -8, 1.0, 0.5);
    }

    public Holder<Biome> baseBiome() { return base; }
    @Override protected MapCodec<UnderworldBiomeSource> codec() { return CODEC; }
    @Override protected Stream<Holder<Biome>> collectPossibleBiomes() { return Stream.of(base, deepDark); }

    @Override
    public Holder<Biome> getNoiseBiome(int quartX, int quartY, int quartZ, Climate.Sampler sampler) {
        int distance = Math.abs(QuartPos.toBlock(quartY) - CITY_ANCHOR_Y);
        if (distance > 32) return base;
        double threshold = 0.35 + Math.max(0, distance - 16) / 24.0;
        int x = QuartPos.toBlock(quartX), z = QuartPos.toBlock(quartZ);
        NormalNoise noise = regions;
        // A datapack can also select this source in a vanilla generator with its own climate sampler.
        double region = noise == null ? sampler.continentalness().compute(new DensityFunction.SinglePointContext(x, 0, z))
                : noise.getValue(x, 0, z);
        return region > threshold ? deepDark : base;
    }
}
