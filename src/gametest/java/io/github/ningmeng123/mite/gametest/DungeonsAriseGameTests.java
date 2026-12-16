package io.github.ningmeng123.mite.gametest;

import io.github.ningmeng123.mite.entity.MobCombat;
import io.github.ningmeng123.mite.entity.MonsterDayScaling;
import io.github.ningmeng123.mite.mixin.MobSpawnTypeAccessor;
import io.github.ningmeng123.mite.progression.PlayerPlacedBlocks;
import io.github.ningmeng123.mite.worldgen.DungeonsAriseStructures;
import io.github.ningmeng123.mite.worldgen.StructureTemplateGeneration;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.HashMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercise final rolls, template placement and actual NeoForge spawner ownership. @author NingMeng123 */
@GameTestHolder("mite")
@PrefixGameTestTemplate(false)
public final class DungeonsAriseGameTests {
    private DungeonsAriseGameTests() {}

    @GameTest(template = "empty")
    public static void eachChestItemRollsOnceBeforeQuantityReduction(GameTestHelper h) {
        var params = chest(h.getLevel(), h.absolutePos(new BlockPos(1, 2, 1)));
        var table = fixture("dungeons_arise:chests/test");
        var random = RandomSource.create(196L);
        int iron = 0, single = 0, bread = 0, breadCount = 0;
        for (int i = 0; i < 2000; i++) {
            var loot = table.getRandomItems(params, random);
            int ingots = count(loot, Items.IRON_INGOT);
            int tags = count(loot, Items.NAME_TAG);
            int food = count(loot, Items.BREAD);
            h.assertTrue(ingots == 0 || ingots == 5, "The two iron stacks share one occurrence and one total");
            h.assertTrue(tags <= 1 && (food == 0 || food == 2 || food == 3) && loot.stream().noneMatch(ItemStack::isEmpty),
                    "Single items survive a successful roll and odd quantities round to either adjacent integer");
            if (ingots > 0) iron++;
            if (tags > 0) single++;
            if (food > 0) bread++;
            breadCount += food;
        }
        for (int n : List.of(iron, single, bread)) h.assertTrue(n > 930 && n < 1070, "50% occurrence in 2000 rolls, got " + n);
        h.assertTrue(Math.abs((double)breadCount / bread - 2.5D) < .1D, "Five items round to two or three with equal probability");
        for (String id : List.of("minecraft:chests/test", "dungeons_arise:spawners/test", "dungeons_arise:pots/test")) {
            var control = fixture(id).getRandomItems(params, random);
            h.assertValueEqual(count(control, Items.IRON_INGOT), 10, "Outside chest rule " + id);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void installedChestTablesAllReachTheFinalRoll(GameTestHelper h) {
        var registries = h.getLevel().getServer().reloadableRegistries();
        // Omit the origin so exploration maps do not start a world search in the test server.
        var params = new LootParams.Builder(h.getLevel()).create(LootContextParamSets.EMPTY);
        int checked = 0;
        for (var id : registries.getKeys(Registries.LOOT_TABLE)) {
            if (!id.getNamespace().equals("dungeons_arise") || !id.getPath().startsWith("chests/")) continue;
            var table = registries.getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id));
            h.assertValueEqual(table.getLootTableId(), id, "Registered table carries its own ID");
            h.assertTrue(table.getRandomItems(params, new RejectItems()).isEmpty(), "Rejected items do not leak from " + id);
            checked++;
        }
        h.assertValueEqual(checked > 0, ModList.get().isLoaded("dungeons_arise"), "Optional chest tables discovered");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void fixedBarrelsAndBorrowedTablesAreReducedOnlyAtGeneration(GameTestHelper h) {
        var level = h.getLevel();
        var source = h.absolutePos(new BlockPos(1, 2, 1));
        var pos = source.east();
        level.setBlockAndUpdate(source, Blocks.BARREL.defaultBlockState());
        var original = (BarrelBlockEntity)level.getBlockEntity(source);
        for (int slot = 0; slot < 10; slot++) {
            var stack = new ItemStack(Items.NAME_TAG);
            stack.set(DataComponents.CUSTOM_NAME, Component.literal("slot " + slot));
            original.setItem(slot, stack);
        }
        var template = new StructureTemplate();
        template.fillFromWorld(level, source, new BlockPos(1, 1, 1), false, null);
        boolean installed = ModList.get().isLoaded("dungeons_arise");
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(
                ResourceLocation.parse(installed ? "dungeons_arise:keep_kayra" : "minecraft:stronghold"));
        try (var scope = StructureTemplateGeneration.generation(level, structure)) {
            template.placeInWorld(level, pos, pos, new StructurePlaceSettings(), RandomSource.create(196), 2);
        }
        var barrel = (BarrelBlockEntity)level.getBlockEntity(pos);
        int kept = barrel.countItem(Items.NAME_TAG);
        h.assertTrue(installed ? kept == 0 || kept == 5 : kept == 10, "Fixed inventory respects its actual structure");
        for (int slot = 0; slot < 10; slot++) if (!barrel.getItem(slot).isEmpty())
            h.assertTrue(ItemStack.matches(original.getItem(slot), barrel.getItem(slot)), "Original slot and name preserved");
        var borrowed = fixture("minecraft:chests/stronghold_library");
        var params = chest(level, pos);
        h.assertValueEqual(borrowed.getRandomItems(params, new RejectItems()).isEmpty(), installed, "Borrowed chest table");
        barrel.setItem(20, new ItemStack(Items.BREAD, 10));
        var saved = barrel.saveWithoutMetadata(level.registryAccess());
        barrel.loadWithComponents(saved, level.registryAccess());
        h.assertValueEqual(barrel.countItem(Items.NAME_TAG), kept, "No second pass on reload");
        h.assertValueEqual(barrel.countItem(Items.BREAD), 10, "Stored player items remain untouched");
        PlayerPlacedBlocks.set(level, pos, true);
        try {
            h.assertValueEqual(count(borrowed.getRandomItems(params, new RejectItems()), Items.IRON_INGOT), 10,
                    "A player container does not inherit the structure's loot rule");
        } finally { PlayerPlacedBlocks.set(level, pos, false); }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void regularAndTrialSpawnersScaleOnlyTheirMonstersOnce(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(1, 2, 1));
        for (boolean trial : List.of(false, true)) {
            level.setBlockAndUpdate(pos, (trial ? Blocks.TRIAL_SPAWNER : Blocks.SPAWNER).defaultBlockState());
            var ordinary = zombie(h, level.getBlockEntity(pos));
            var owner = dungeonSpawner(h, pos, trial);
            var savedOwner = owner.saveWithFullMetadata(level.registryAccess());
            var restored = BlockEntity.loadStatic(pos, owner.getBlockState(), savedOwner, level.registryAccess());
            restored.setLevel(level);
            h.assertTrue(DungeonsAriseStructures.owns(restored), "Structure provenance survives a block entity reload");
            var boosted = zombie(h, restored);
            var unrelated = zombie(h, null);
            close(h, ordinary.getMaxHealth(), unrelated.getMaxHealth(), "Unrelated spawners and nearby monsters");
            close(h, ordinary.getAttributeValue(Attributes.ARMOR), 6D, "Ordinary armor");
            close(h, boosted.getMaxHealth(), ordinary.getMaxHealth() * 1.5D, "Maximum health");
            close(h, boosted.getHealth(), ordinary.getHealth() * 1.5D, "Initial health");
            close(h, boosted.getAttributeValue(Attributes.ARMOR), 9D, "Armor");
            close(h, hit(h, boosted, false), hit(h, ordinary, false) * 1.5D, "Actual melee damage");
            close(h, hit(h, boosted, true), hit(h, ordinary, true) * 1.5D, "Owned projectile damage");
            var magma = EntityType.MAGMA_CUBE.create(level);
            magma.setSize(2, true);
            spawn(h, magma, restored);
            close(h, MobCombat.naturalArmorInput(magma, magma.damageSources().mobAttack(ordinary), 20F),
                    14D, "Magma cube's four natural defense points become six");
            var cow = EntityType.COW.create(level);
            cow.getAttribute(Attributes.ARMOR).setBaseValue(6D);
            spawn(h, cow, restored);
            close(h, cow.getAttributeValue(Attributes.ARMOR), 6D, "Non-hostile spawner output keeps its armor");
            boosted.setHealth(boosted.getMaxHealth() * .5F);
            var loaded = EntityType.ZOMBIE.create(level);
            loaded.load(boosted.saveWithoutId(new CompoundTag()));
            NeoForge.EVENT_BUS.post(new EntityJoinLevelEvent(loaded, level, true));
            MonsterDayScaling.refresh(loaded);
            close(h, loaded.getHealth(), boosted.getHealth(), "Wounds survive a reload");
            close(h, loaded.getAttributeValue(Attributes.ARMOR), 9D, "No duplicate modifier");
            close(h, hit(h, loaded, true), hit(h, boosted, true), "Damage after reload");
            PlayerPlacedBlocks.set(level, pos, true);
            try {
                close(h, zombie(h, restored).getMaxHealth(), ordinary.getMaxHealth(), "Player-placed spawner");
            } finally { PlayerPlacedBlocks.set(level, pos, false); }
        }
        h.succeed();
    }

    private static BlockEntity dungeonSpawner(GameTestHelper h, BlockPos pos, boolean trial) {
        var level = h.getLevel();
        if (!ModList.get().isLoaded("dungeons_arise")) {
            // Model a marked block loaded after the optional mod was removed.
            var entity = level.getBlockEntity(pos);
            entity.getPersistentData().putBoolean("mite:dungeons_arise_structure", true);
            return entity;
        }
        String name = trial ? "infested_temple" : "plague_asylum";
        String template = trial ? "infested_temple_spawner_1_spider" : "plague_asylum_witch_0";
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(ResourceLocation.parse("dungeons_arise:" + name));
        var element = StructurePoolElement.single("dungeons_arise:" + name + "/" + template).apply(StructureTemplatePool.Projection.RIGID);
        var bounds = element.getBoundingBox(level.getStructureManager(), pos, Rotation.NONE);
        var piece = new PoolElementStructurePiece(level.getStructureManager(), element, pos, 0, Rotation.NONE, bounds,
                LiquidSettings.IGNORE_WATERLOGGING);
        var start = new StructureStart(structure, new ChunkPos(pos), 0, new PiecesContainer(List.of(piece)));
        // Simulate a chunk generated before the marker existed, then remove the reference to test new placement.
        var chunk = level.getChunkAt(pos);
        var starts = new HashMap<>(chunk.getAllStarts());
        var references = new HashMap<>(chunk.getAllReferences());
        references.replaceAll((key, positions) -> new LongOpenHashSet(positions));
        try {
            chunk.setStartForStructure(structure, start);
            chunk.addReferenceForStructure(structure, chunk.getPos().toLong());
            h.assertTrue(DungeonsAriseStructures.owns(level.getBlockEntity(pos)), "Existing structure pieces identify old spawners");
        } finally {
            chunk.setAllStarts(starts);
            chunk.setAllReferences(references);
        }
        start.placeInChunk(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(196),
                bounds, new ChunkPos(pos));
        return level.getBlockEntity(pos);
    }

    private static Mob zombie(GameTestHelper h, BlockEntity owner) {
        Mob mob = EntityType.ZOMBIE.create(h.getLevel());
        mob.getAttribute(Attributes.ARMOR).setBaseValue(6D);
        spawn(h, mob, owner);
        return mob;
    }

    private static void spawn(GameTestHelper h, Mob mob, BlockEntity owner) {
        var level = h.getLevel();
        mob.moveTo(h.absolutePos(new BlockPos(1, 3, 1)).getCenter());
        mob.setNoAi(true);
        if (owner != null) {
            boolean trial = owner instanceof TrialSpawnerBlockEntity;
            EventHooks.finalizeMobSpawnSpawner(mob, level, level.getCurrentDifficultyAt(mob.blockPosition()),
                    trial ? MobSpawnType.TRIAL_SPAWNER : MobSpawnType.SPAWNER, null,
                    trial ? ((TrialSpawnerBlockEntity)owner).getTrialSpawner() : ((SpawnerBlockEntity)owner).getSpawner(), false);
        }
        ((MobSpawnTypeAccessor)mob).mite$setSpawnType(MobSpawnType.SPAWN_EGG);
        NeoForge.EVENT_BUS.post(new EntityJoinLevelEvent(mob, level, false));
    }

    private static double hit(GameTestHelper h, Mob attacker, boolean ranged) {
        var target = EntityType.COW.create(attacker.level());
        target.moveTo(attacker.position().add(0D, 0D, 1D));
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200D);
        target.setHealth(200F);
        if (ranged) {
            var arrow = EntityType.ARROW.create(attacker.level());
            arrow.setOwner(attacker);
            h.assertTrue(target.hurt(target.damageSources().arrow(arrow, attacker), 6F), "Arrow landed");
        } else h.assertTrue(attacker.doHurtTarget(target), "Melee landed");
        return target.getMaxHealth() - target.getHealth();
    }

    private static void close(GameTestHelper h, double value, double expected, String message) {
        h.assertTrue(Math.abs(value - expected) < .0001D, message + " expected " + expected + " got " + value);
    }

    private static LootParams chest(ServerLevel level, BlockPos pos) {
        return new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, pos.getCenter()).create(LootContextParamSets.CHEST);
    }

    private static LootTable fixture(String id) {
        LootTable.Builder builder = LootTable.lootTable().setParamSet(LootContextParamSets.CHEST);
        for (var item : List.of(new ItemStack(Items.IRON_INGOT, 4), new ItemStack(Items.IRON_INGOT, 6),
                new ItemStack(Items.NAME_TAG), new ItemStack(Items.BREAD, 5))) {
            builder.withPool(LootPool.lootPool().add(LootItem.lootTableItem(item.getItem())
                    .apply(SetItemCountFunction.setCount(ConstantValue.exactly(item.getCount())))));
        }
        var table = builder.build();
        table.setLootTableId(ResourceLocation.parse(id));
        return table;
    }

    private static int count(List<ItemStack> loot, Item item) {
        return loot.stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    private static final class RejectItems extends LegacyRandomSource {
        RejectItems() { super(196L); }
        @Override public int nextInt(int bound) { return bound == 100 ? 99 : super.nextInt(bound); }
    }
}
