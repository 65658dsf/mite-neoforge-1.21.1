package io.github.ningmeng123.mite.worldgen;

import com.mojang.serialization.MapCodec;
import io.github.ningmeng123.mite.registry.MiteAttachments;
import io.github.ningmeng123.mite.registry.MiteWorldBlocks;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;
import java.util.function.Function;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.data.worldgen.placement.CavePlacements;
import net.neoforged.neoforge.common.world.BiomeGenerationSettingsBuilder;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.structure.StructureSet;

/** Modern chunk lifecycle around the explicit height adaptation, with biome feature slots for ores. @author NingMeng123 */
public final class R196UnderworldGenerator extends ChunkGenerator {
    public static final MapCodec<R196UnderworldGenerator> CODEC = UnderworldBiomeSource.CODEC
            .xmap(R196UnderworldGenerator::new, generator -> generator.source).stable();
    private final UnderworldBiomeSource source;
    private volatile ModernUnderworldTerrain terrain;

    private R196UnderworldGenerator(UnderworldBiomeSource source) {
        super(source, generationSettings(source));
        this.source = source;
    }

    private static Function<Holder<Biome>, BiomeGenerationSettings> generationSettings(UnderworldBiomeSource source) {
        // Biome modifiers can replace the settings after decoding. Cache by the resolved settings
        // so ores and other underworld features remain available inside the Deep Dark.
        BiFunction<BiomeGenerationSettings, BiomeGenerationSettings, BiomeGenerationSettings> withSculk =
                Util.memoize((base, deepDark) -> {
                    var result = new BiomeGenerationSettingsBuilder(base);
                    for (int step = 0; step < deepDark.features().size(); step++) {
                        for (var feature : deepDark.features().get(step)) {
                            if (feature.is(CavePlacements.SCULK_PATCH_DEEP_DARK) || feature.is(CavePlacements.SCULK_VEIN)) {
                                result.addFeature(step, feature);
                            }
                        }
                    }
                    return result.build();
                });
        return biome -> biome.is(Biomes.DEEP_DARK)
                ? withSculk.apply(source.baseBiome().value().getGenerationSettings(), biome.value().getGenerationSettings())
                : biome.value().getGenerationSettings();
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() { return CODEC; }

    @Override
    public ChunkGeneratorStructureState createState(HolderLookup<StructureSet> structures, RandomState state, long seed) {
        terrain = new ModernUnderworldTerrain(seed);
        source.initialize(seed);
        return ChunkGeneratorStructureState.createForNormal(state, seed, biomeSource, structures);
    }

    private ModernUnderworldTerrain terrain() {
        ModernUnderworldTerrain current = terrain;
        if (current == null) throw new IllegalStateException("Underworld generator has not received the level seed");
        return current;
    }

    public static BlockState stateFor(byte block) {
        return switch (block) {
            case R196UnderworldTerrain.STONE -> Blocks.STONE.defaultBlockState();
            case ModernUnderworldTerrain.DEEPSLATE -> Blocks.DEEPSLATE.defaultBlockState();
            case R196UnderworldTerrain.BEDROCK -> Blocks.BEDROCK.defaultBlockState();
            case R196UnderworldTerrain.WATER -> Blocks.WATER.defaultBlockState();
            case R196UnderworldTerrain.COBWEB -> Blocks.COBWEB.defaultBlockState();
            case R196UnderworldTerrain.MANTLE -> MiteWorldBlocks.MANTLE.get().defaultBlockState();
            default -> Blocks.AIR.defaultBlockState();
        };
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState state,
                                                       StructureManager structures, ChunkAccess chunk) {
        byte[] blocks = terrain().generate(chunk.getPos().x, chunk.getPos().z);
        BlockPos.MutableBlockPos position = new BlockPos.MutableBlockPos();
        Heightmap ocean = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        Heightmap surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        int min = Math.max(getMinY(), chunk.getMinBuildHeight());
        int max = Math.min(getMinY() + getGenDepth(), chunk.getMaxBuildHeight());
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = min; y < max; y++) {
                    byte block = blocks[ModernUnderworldTerrain.index(x, y, z)];
                    if (block == R196UnderworldTerrain.AIR) continue;
                    BlockState blockState = stateFor(block);
                    chunk.setBlockState(position.set(x, y, z), blockState, false);
                    ocean.update(x, y, z, blockState);
                    surface.update(x, y, z, blockState);
                }
            }
        }
        chunk.setData(MiteAttachments.UNDERWORLD_LAYOUT_VERSION.get(), ModernUnderworldTerrain.CURRENT_LAYOUT_VERSION);
        return CompletableFuture.completedFuture(chunk);
    }

    @Override
    public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structures) {
        R196UnderworldVegetation.decorate(level, chunk.getPos().x, chunk.getPos().z, terrain().hashedSeed());
        UnderworldSpringGeneration.decorate(level, chunk.getPos().x, chunk.getPos().z, terrain().hashedSeed());
        super.applyBiomeDecoration(level, chunk, structures);
    }

    @Override
    public void applyCarvers(WorldGenRegion level, long seed, RandomState state, BiomeManager biomes,
                             StructureManager structures, ChunkAccess chunk, GenerationStep.Carving step) {
        // R196 constructs a Nether cave generator but never invokes it for this dimension.
    }

    @Override
    public void buildSurface(WorldGenRegion level, StructureManager structures, RandomState state, ChunkAccess chunk) {}
    @Override
    public void spawnOriginalMobs(WorldGenRegion level) {}
    @Override
    public int getMinY() { return ModernUnderworldTerrain.MIN_Y; }
    @Override
    public int getGenDepth() { return ModernUnderworldTerrain.HEIGHT; }
    @Override
    public int getSeaLevel() { return ModernUnderworldTerrain.SEA_LEVEL; }
    @Override
    public int getSpawnHeight(LevelHeightAccessor level) { return ModernUnderworldTerrain.SPAWN_HEIGHT; }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState state) {
        byte[] blocks = terrain().generate(Math.floorDiv(x, 16), Math.floorDiv(z, 16));
        BlockState[] column = new BlockState[level.getHeight()];
        for (int i = 0; i < column.length; i++) {
            int y = level.getMinBuildHeight() + i;
            column[i] = y >= getMinY() && y < getMinY() + getGenDepth()
                    ? stateFor(blocks[ModernUnderworldTerrain.index(Math.floorMod(x, 16), y, Math.floorMod(z, 16))])
                    : Blocks.AIR.defaultBlockState();
        }
        return new NoiseColumn(level.getMinBuildHeight(), column);
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types heightmap, LevelHeightAccessor level, RandomState state) {
        NoiseColumn column = getBaseColumn(x, z, level, state);
        for (int y = Math.min(getMinY() + getGenDepth(), level.getMaxBuildHeight()) - 1;
             y >= Math.max(getMinY(), level.getMinBuildHeight()); y--) {
            if (heightmap.isOpaque().test(column.getBlock(y))) return y + 1;
        }
        return level.getMinBuildHeight();
    }

    @Override
    public void addDebugScreenInfo(List<String> lines, RandomState state, BlockPos position) {
        lines.add("MITE underworld: min Y -64, height 384, mantle -64..-60, cavern 116..307");
        lines.add("Scattered portal mantle at Y " + ModernUnderworldTerrain.MIN_PORTAL_MANTLE_Y + ".."
                + ModernUnderworldTerrain.MAX_PORTAL_MANTLE_Y + " in newly generated terrain");
    }
}
