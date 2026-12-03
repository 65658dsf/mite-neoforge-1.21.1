package io.github.ningmeng123.mite.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.ningmeng123.mite.worldgen.R196UnderworldGenerator;
import io.github.ningmeng123.mite.worldgen.UnderworldBiomeSource;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Place the vanilla city at cavern height only in the MITE underworld. @author NingMeng123 */
@Mixin(JigsawStructure.class)
public abstract class UnderworldAncientCityMixin {
    @ModifyExpressionValue(method = "findGenerationPoint", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/heightproviders/HeightProvider;sample(Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/level/levelgen/WorldGenerationContext;)I"))
    private int mite$cityCavernHeight(int height, Structure.GenerationContext context) {
        if (context.chunkGenerator() instanceof R196UnderworldGenerator
                && context.registryAccess().registryOrThrow(Registries.STRUCTURE).get(BuiltinStructures.ANCIENT_CITY) == (Object)this) {
            return UnderworldBiomeSource.CITY_ANCHOR_Y;
        }
        return height;
    }

    @Mixin(ChunkGeneratorStructureState.class)
    public static abstract class StructureSets {
        @Inject(method = "hasBiomesForStructureSet", at = @At("HEAD"), cancellable = true)
        private static void mite$underworldStructures(StructureSet set, BiomeSource source, CallbackInfoReturnable<Boolean> cir) {
            if (source instanceof UnderworldBiomeSource underworld) {
                // Deep Dark also belongs to several overworld structure tags. Keep the previously
                // eligible underworld sets (including datapacks) and add the ancient city.
                cir.setReturnValue(set.structures().stream().anyMatch(entry -> entry.structure().is(BuiltinStructures.ANCIENT_CITY)
                        || entry.structure().value().biomes().contains(underworld.baseBiome())));
            }
        }
    }
}
