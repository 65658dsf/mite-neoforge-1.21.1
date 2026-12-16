package io.github.ningmeng123.mite.gametest;

import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.EyeOfEnder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercise both native flight outcomes without statistically flaky sampling. @author NingMeng123 */
@GameTestHolder("mite_mossy_dungeon_eye")
@PrefixGameTestTemplate(false)
public final class LocatorEyeGameTests {
    @GameTest(template = "empty")
    public static void launchRollDecidesTheOnlyDropEvenAcrossEntityReload(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(1, 3, 1));
        var tested = new HashSet<Integer>();
        for (long seed = 0; seed < 64 && tested.size() < 5; seed++) {
            int roll = RandomSource.create(seed).nextInt(5);
            if (!tested.add(roll)) continue;
            var eye = new EyeOfEnder(level, pos.getX(), pos.getY(), pos.getZ());
            eye.setItem(new ItemStack(Items.ENDER_EYE, 4));
            eye.getRandom().setSeed(seed);
            eye.signalTo(pos.east(10));
            var saved = eye.saveWithoutId(new CompoundTag());
            var restored = new EyeOfEnder(level, pos.getX(), pos.getY(), pos.getZ());
            restored.load(saved);
            try (var spawns = new SpawnedEntityCapture(level, entity -> entity instanceof ItemEntity)) {
                for (int tick = 0; tick < 81; tick++) restored.tick();
                var drops = spawns.live(ItemEntity.class);
                h.assertTrue(restored.isRemoved(), "Flight ends on the native tick");
                h.assertValueEqual(drops.size(), roll == 0 ? 0 : 1, "Only zero shatters the eye");
                if (roll != 0) h.assertTrue(drops.getFirst().getItem().is(Items.ENDER_EYE)
                        && drops.getFirst().getItem().getCount() == 1, "Just the launched item returns");
            }
        }
        h.assertValueEqual(tested.size(), 5, "Covered every native launch roll");
        h.succeed();
    }
}
