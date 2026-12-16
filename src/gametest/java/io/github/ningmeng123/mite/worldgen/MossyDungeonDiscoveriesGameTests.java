package io.github.ningmeng123.mite.worldgen;

import java.io.IOException;
import java.nio.file.Files;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Old player histories are merged once and never cross a world or dimension boundary. @author NingMeng123 */
@GameTestHolder("mite_mossy_dungeon_eye")
@PrefixGameTestTemplate(false)
public final class MossyDungeonDiscoveriesGameTests {
    private static final String OVERWORLD = "minecraft:overworld";
    private static final String UNDERWORLD = "mite:underworld";

    @GameTest(template = "empty")
    public static void mergesOfflinePlayersAndSingleplayerOwnerBeforeAnySearch(GameTestHelper h) throws IOException {
        var players = Files.createTempDirectory("mite-dungeon-history-");
        var first = players.resolve(UUID.randomUUID() + ".dat");
        var second = players.resolve(UUID.randomUUID() + ".dat");
        try {
            NbtIo.writeCompressed(player(OVERWORLD, 12, 34), first);
            NbtIo.writeCompressed(player(OVERWORLD, 34, 56), second);
            var history = new MossyDungeonDiscoveries();
            history.importLegacy(players, player(UNDERWORLD, 78));
            for (long found : new long[]{12, 34, 56}) {
                h.assertTrue(history.contains(OVERWORLD, found), "Both offline players' discoveries are included");
                h.assertFalse(history.contains(UNDERWORLD, found), "Coordinates are scoped to a dimension");
            }
            h.assertTrue(history.contains(UNDERWORLD, 78) && !history.contains(OVERWORLD, 78),
                    "The singleplayer owner's records keep their original dimension");
            h.assertFalse(new MossyDungeonDiscoveries().contains(OVERWORLD, 12), "Worlds have independent histories");
            var registries = h.getLevel().registryAccess();
            var saved = history.save(new CompoundTag(), registries);
            h.assertValueEqual(saved.getCompound("rooms").getLongArray(OVERWORLD).length, 3, "Duplicate claims merge");
            var reloaded = MossyDungeonDiscoveries.load(saved, registries);
            reloaded.importLegacy(players, player(OVERWORLD, 99));
            h.assertTrue(reloaded.contains(OVERWORLD, 56) && !reloaded.contains(OVERWORLD, 99)
                    && !reloaded.isDirty(), "Reload uses the shared history without importing a second time");
        } finally {
            Files.deleteIfExists(first);
            Files.deleteIfExists(second);
            Files.deleteIfExists(players);
        }
        h.succeed();
    }

    private static CompoundTag player(String dimension, long... positions) {
        var rooms = new CompoundTag();
        rooms.putLongArray(dimension, positions);
        var persistent = new CompoundTag();
        persistent.put("mite:located_monster_rooms", rooms);
        var data = new CompoundTag();
        data.put(Player.PERSISTED_NBT_TAG, persistent);
        var player = new CompoundTag();
        player.put("NeoForgeData", data);
        return player;
    }
}
