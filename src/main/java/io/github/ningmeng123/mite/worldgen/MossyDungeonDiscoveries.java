package io.github.ningmeng123.mite.worldgen;

import io.github.ningmeng123.mite.Mite;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.visitors.CollectFields;
import net.minecraft.nbt.visitors.FieldSelector;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/** One history per world, keyed by dimension and spawner position. @author NingMeng123 */
@EventBusSubscriber(modid = Mite.MOD_ID)
public final class MossyDungeonDiscoveries extends SavedData {
    public static final String NAME = "mite_mossy_dungeon_discoveries";
    private static final String LEGACY_KEY = "mite:located_monster_rooms";
    private static final Factory<MossyDungeonDiscoveries> FACTORY =
            new Factory<>(MossyDungeonDiscoveries::new, MossyDungeonDiscoveries::load);
    private final Map<String, LongSet> rooms = new HashMap<>();
    private boolean legacyImported;

    public static MossyDungeonDiscoveries get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    boolean contains(String dimension, long position) {
        return rooms.getOrDefault(dimension, LongSet.of()).contains(position);
    }

    void record(String dimension, long position) {
        if (rooms.computeIfAbsent(dimension, key -> new LongOpenHashSet()).add(position)) setDirty();
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag positions = new CompoundTag();
        rooms.forEach((dimension, found) -> positions.putLongArray(dimension, found.toLongArray()));
        tag.put("rooms", positions);
        tag.putBoolean("legacyImported", legacyImported);
        return tag;
    }

    public static MossyDungeonDiscoveries load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new MossyDungeonDiscoveries();
        data.merge(tag.getCompound("rooms"));
        data.legacyImported = tag.getBoolean("legacyImported");
        return data;
    }

    private void merge(CompoundTag positions) {
        for (String dimension : positions.getAllKeys()) {
            var found = rooms.computeIfAbsent(dimension, key -> new LongOpenHashSet());
            for (long position : positions.getLongArray(dimension)) found.add(position);
        }
    }

    @SubscribeEvent
    public static void serverStarted(ServerStartedEvent event) {
        var server = event.getServer();
        get(server.overworld()).importLegacy(server.getWorldPath(LevelResource.PLAYER_DATA_DIR),
                server.getWorldData().getLoadedPlayerTag());
    }

    /** Include offline players before the first search. Read only the old eye history and leave player files intact. */
    void importLegacy(Path directory, @Nullable CompoundTag owner) {
        if (legacyImported) return;
        if (owner != null) mergePlayer(owner);
        boolean complete = true;
        if (Files.isDirectory(directory)) {
            try (var players = Files.newDirectoryStream(directory, "*.dat")) {
                for (Path file : players) {
                    if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) continue;
                    try {
                        var fields = new CollectFields(new FieldSelector("NeoForgeData", Player.PERSISTED_NBT_TAG,
                                CompoundTag.TYPE, LEGACY_KEY));
                        NbtIo.parseCompressed(file, fields, NbtAccounter.unlimitedHeap());
                        if (fields.getResult() instanceof CompoundTag player) mergePlayer(player);
                    } catch (IOException | RuntimeException error) {
                        complete = false;
                        Mite.LOGGER.warn("Could not import dungeon eye history from {}", file, error);
                    }
                }
            } catch (IOException | java.nio.file.DirectoryIteratorException error) {
                complete = false;
                Mite.LOGGER.warn("Could not read dungeon eye histories from {}", directory, error);
            }
        }
        legacyImported = complete;
        setDirty();
    }

    private void mergePlayer(CompoundTag player) {
        merge(player.getCompound("NeoForgeData").getCompound(Player.PERSISTED_NBT_TAG).getCompound(LEGACY_KEY));
    }
}
