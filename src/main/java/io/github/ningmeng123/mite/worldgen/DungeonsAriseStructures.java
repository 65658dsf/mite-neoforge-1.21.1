package io.github.ningmeng123.mite.worldgen;

import io.github.ningmeng123.mite.loot.DungeonsAriseLoot;
import io.github.ningmeng123.mite.progression.PlayerPlacedBlocks;
import io.github.ningmeng123.mite.rules.StructureUnlockRules;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity;

/** Keep the template's origin even when a structure borrows another mod's loot table. @author NingMeng123 */
public final class DungeonsAriseStructures {
    private static final String GENERATED = "mite:dungeons_arise_structure";

    private DungeonsAriseStructures() {}

    public static void templateLoaded(BlockEntity entity, CompoundTag tag) {
        var generation = StructureTemplateGeneration.current();
        if (generation == null || !generation.id().getNamespace().equals(StructureUnlockRules.DUNGEONS_ARISE)) return;
        if (!(entity instanceof SpawnerBlockEntity || entity instanceof TrialSpawnerBlockEntity
                || entity instanceof ChestBlockEntity || entity instanceof BarrelBlockEntity)) return;
        entity.getPersistentData().putBoolean(GENERATED, true);
        // A few barrels contain fixed stacks. Only touch them during placement, never when loading a save.
        if (entity instanceof Container container && !tag.contains("LootTable")
                && !tag.getList("Items", Tag.TAG_COMPOUND).isEmpty()) {
            DungeonsAriseLoot.reduceFixed(container, RandomSource.create(generation.level().getSeed() ^ entity.getBlockPos().asLong()));
        }
    }

    public static boolean owns(BlockEntity entity) {
        if (!(entity.getLevel() instanceof ServerLevel level) || PlayerPlacedBlocks.isPlaced(level, entity.getBlockPos())) return false;
        if (entity.getPersistentData().getBoolean(GENERATED)) return true;
        if (entity instanceof SpawnerBlockEntity spawner && MossyDungeonLocator.isGeneratedRoom(spawner)) return false;
        // Old chunks predate the marker. Limit this fallback to actual pieces, excluding gaps between them.
        return level.structureManager().getStructureWithPieceAt(entity.getBlockPos(), structure -> structure.unwrapKey()
                .map(key -> key.location().getNamespace().equals(StructureUnlockRules.DUNGEONS_ARISE)).orElse(false)).isValid();
    }
}
