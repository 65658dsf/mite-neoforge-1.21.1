package io.github.ningmeng123.mite.gametest;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import net.minecraft.core.IdMapper;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.util.Mth;
import net.minecraft.util.SimpleBitStorage;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Checks saved palette order, every storage word and native NBT reload. @author NingMeng123 */
@GameTestHolder("mite_path_perf")
@PrefixGameTestTemplate(false)
public final class ChunkPalettePackingGameTests {
    @GameTest(template = "empty", batch = "cave_chunk_storage")
    public static void packedSectionsRetainFirstSeenOrderAndEveryVoxel(GameTestHelper h) {
        var ids = new IdMapper<Object>();
        for (int i = 0; i < 512; i++) ids.add(new Object());
        for (var strategy : new PalettedContainer.Strategy[]{PalettedContainer.Strategy.SECTION_STATES,
                PalettedContainer.Strategy.SECTION_BIOMES}) {
            var container = new PalettedContainer<>(ids, ids.byId(29), strategy);
            int side = strategy == PalettedContainer.Strategy.SECTION_STATES ? 16 : 4;
            check(h, ids, strategy, container, side);
            for (int count : new int[]{3, 16, 61, 307, 2, 1}) {
                for (int y = 0; y < side; y++) for (int z = 0; z < side; z++) for (int x = 0; x < side; x++) {
                    int linear = (y * side + z) * side + x;
                    container.set(x, y, z, ids.byId(29 + ((linear * 37 + linear / 11) % count)));
                }
                check(h, ids, strategy, container, side);
            }
        }
        h.succeed();
    }

    private static void check(GameTestHelper h, IdMapper<Object> ids, PalettedContainer.Strategy strategy,
            PalettedContainer<Object> container, int side) {
        var expected = new LinkedHashMap<Object,Integer>();
        int[] cells = new int[side * side * side];
        for (int y = 0; y < side; y++) for (int z = 0; z < side; z++) for (int x = 0; x < side; x++)
            cells[strategy.getIndex(x,y,z)] = expected.computeIfAbsent(container.get(x,y,z), ignored -> expected.size());
        var packed = container.pack(ids, strategy);
        h.assertTrue(packed.paletteEntries().equals(new ArrayList<>(expected.keySet())), "Palette entries retain first-use order");
        int bits = Mth.ceillog2(expected.size());
        if (bits == 0) h.assertTrue(packed.storage().isEmpty(), "Uniform sections have no storage array");
        else {
            if (side == 16) bits = Math.max(4, bits);
            long[] reference = new SimpleBitStorage(bits, cells.length, cells).getRaw();
            h.assertTrue(Arrays.equals(reference, packed.storage().orElseThrow().toArray()), "Packed storage is bit-for-bit identical");
        }
        var codec = PalettedContainer.codecRW(ids, Codec.INT.xmap(ids::byId, ids::getId), strategy, ids.byId(0));
        var nbt = codec.encodeStart(NbtOps.INSTANCE, container).getOrThrow();
        var decoded = codec.parse(NbtOps.INSTANCE, nbt).getOrThrow();
        for (int y = 0; y < side; y++) for (int z = 0; z < side; z++) for (int x = 0; x < side; x++)
            h.assertTrue(decoded.get(x,y,z) == container.get(x,y,z), "Native NBT reload preserves the original value");
    }
}
