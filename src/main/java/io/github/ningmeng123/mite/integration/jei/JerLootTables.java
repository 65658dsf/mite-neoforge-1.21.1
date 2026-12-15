package io.github.ningmeng123.mite.integration.jei;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.item.RemovedDiamondEquipment;
import io.github.ningmeng123.mite.mixin.client.NestedLootTableAccess;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import jeresources.api.drop.LootDrop;
import jeresources.util.LootTableHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.VanillaPackResources;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.fml.ModList;

/** A JEI registration lasts for one connection. Remote clients do not receive server loot registries. @author NingMeng123 */
final class JerLootTables implements AutoCloseable {
    private final Minecraft client = Minecraft.getInstance();
    private final MinecraftServer server;
    private final Map<ResourceKey<LootTable>, LootTable> tables = new HashMap<>();
    private VanillaPackResources vanilla;

    JerLootTables(MinecraftServer server) { this.server = server; }

    LootTable get(ResourceKey<LootTable> key) {
        return tables.computeIfAbsent(key, this::load);
    }

    private LootTable load(ResourceKey<LootTable> key) {
        if (server != null) return server.reloadableRegistries().getLootTable(key);
        if (client.level == null) return LootTable.EMPTY;
        var id = key.location().withPrefix("loot_table/").withSuffix(".json");
        try (var stream = open(id)) {
            if (stream == null) return LootTable.EMPTY;
            var json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
            var ops = client.level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
            return LootTable.DIRECT_CODEC.parse(ops, json).getOrThrow();
        } catch (Exception ex) {
            Mite.LOGGER.warn("Could not read bundled loot table {} for JER", id, ex);
            return LootTable.EMPTY;
        }
    }

    private InputStream open(ResourceLocation id) throws java.io.IOException {
        if (id.getNamespace().equals("minecraft")) {
            if (vanilla == null) vanilla = ServerPacksSource.createVanillaPackSource();
            var resource = vanilla.getResource(PackType.SERVER_DATA, id);
            return resource == null ? null : resource.get();
        }
        var owner = ModList.get().getModFileById(id.getNamespace());
        if (owner == null) return null;
        var path = owner.getFile().findResource("data", id.getNamespace(), id.getPath());
        return Files.isRegularFile(path) ? Files.newInputStream(path) : null;
    }

    List<LootDrop> drops(ResourceKey<LootTable> key) {
        List<LootDrop> result = new ArrayList<>();
        collect(get(key), new HashSet<>(), result);
        result.removeIf(drop -> drop.item.isEmpty() || RemovedDiamondEquipment.isRemoved(drop.item)
                || drop.item.is(Items.WOODEN_AXE) || drop.item.is(Items.WOODEN_PICKAXE));
        return result;
    }

    // JER only traverses DynamicLoot. 1.21's minecraft:loot_table is a NestedLootTable.
    private void collect(LootTable table, Set<LootTable> visited, List<LootDrop> result) {
        if (table == LootTable.EMPTY || !visited.add(table)) return;
        result.addAll(LootTableHelper.toDrops(table));
        for (var pool : LootTableHelper.getPools(table)) {
            for (var entry : LootTableHelper.getLootEntries(pool)) {
                if (entry instanceof NestedLootTableAccess nested)
                    collect(nested.mite$contents().map(this::get, inline -> inline), visited, result);
            }
        }
    }

    @Override public void close() {
        if (vanilla != null) vanilla.close();
    }
}
