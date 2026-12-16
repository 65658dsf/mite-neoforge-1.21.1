package io.github.ningmeng123.mite.worldgen;

import javax.annotation.Nullable;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.structure.Structure;

/** Track the owning structure through nested template calls, including /place structure. @author NingMeng123 */
public record StructureTemplateGeneration(WorldGenLevel level, ResourceLocation id) {
    private static final ThreadLocal<StructureTemplateGeneration> CURRENT = new ThreadLocal<>();

    @FunctionalInterface public interface Scope extends AutoCloseable { @Override void close(); }

    @Nullable
    public static StructureTemplateGeneration current() { return CURRENT.get(); }

    public static Scope generation(WorldGenLevel level, Structure structure) {
        var previous = CURRENT.get();
        var id = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(structure);
        if (id == null) CURRENT.remove();
        else CURRENT.set(new StructureTemplateGeneration(level, id));
        return () -> { if (previous == null) CURRENT.remove(); else CURRENT.set(previous); };
    }
}
