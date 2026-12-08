package io.github.ningmeng123.mite.worldgen;

import com.mojang.serialization.MapCodec;
import io.github.ningmeng123.mite.registry.DesertArms;
import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.ModifiableBiomeInfo;

/** Each riding party follows the natural habitat of its rider. @author NingMeng123 */
public record HorseJockeyBiomeModifier(int weight) implements BiomeModifier {
    public static final MapCodec<HorseJockeyBiomeModifier> CODEC = com.mojang.serialization.Codec.intRange(1, Integer.MAX_VALUE)
            .fieldOf("weight").xmap(HorseJockeyBiomeModifier::new, HorseJockeyBiomeModifier::weight);

    @Override public void modify(Holder<Biome> biome, Phase phase, ModifiableBiomeInfo.BiomeInfo.Builder builder) {
        if (phase != Phase.ADD || !biome.is(BiomeTags.IS_OVERWORLD)) return;
        var spawns = builder.getMobSpawnSettings();
        var monsters = spawns.getSpawner(MobCategory.MONSTER);
        if (monsters.stream().anyMatch(entry -> entry.type == EntityType.SKELETON))
            spawns.addSpawn(MobCategory.MONSTER, new SpawnerData(DesertArms.SKELETON_HORSE_JOCKEY.get(), weight, 1, 1));
        if (monsters.stream().anyMatch(entry -> entry.type == EntityType.ZOMBIE))
            spawns.addSpawn(MobCategory.MONSTER, new SpawnerData(DesertArms.ZOMBIE_HORSE_JOCKEY.get(), weight, 1, 1));
    }

    @Override public MapCodec<? extends BiomeModifier> codec() { return CODEC; }
}
