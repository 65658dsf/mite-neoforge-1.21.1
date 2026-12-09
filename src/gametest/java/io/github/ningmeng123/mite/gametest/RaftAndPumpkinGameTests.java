package io.github.ningmeng123.mite.gametest;

import io.github.ningmeng123.mite.entity.FourPersonRaft;
import io.github.ningmeng123.mite.registry.MiteItems;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercise the actual registry entries, seats, recipe and patch placement. @author NingMeng123 */
@GameTestHolder("mite_feedback")
@PrefixGameTestTemplate(false)
public final class RaftAndPumpkinGameTests {
    @GameTest(template = "empty")
    public static void fourPlayersHaveSeparateSeatsAndTheRaftSurvivesReload(GameTestHelper helper) {
        var level = helper.getLevel();
        var input = CraftingInput.of(3, 2, List.of(new ItemStack(Items.OAK_PLANKS), ItemStack.EMPTY,
                new ItemStack(Items.OAK_PLANKS), new ItemStack(Items.OAK_PLANKS),
                new ItemStack(Items.SPRUCE_BOAT), new ItemStack(Items.OAK_PLANKS)));
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow();
        helper.assertTrue(recipe.value().assemble(input, level.registryAccess()).is(MiteItems.FOUR_PERSON_RAFT), "U-shaped boat upgrade");
        var origin = helper.absolutePos(new BlockPos(1, 2, 1));
        var raft = new Boat(level, origin.getX(), origin.getY(), origin.getZ());
        helper.assertValueEqual(raft.getBbWidth(), 1.375F, "An ordinary boat uses its native width");
        raft.setVariant(FourPersonRaft.TYPE.getValue());
        helper.assertValueEqual(raft.getBbWidth(), 2.75F, "Selecting the raft updates its collision width immediately");
        raft.setVariant(Boat.Type.OAK);
        helper.assertValueEqual(raft.getBbWidth(), 1.375F, "Switching back restores the ordinary hull");
        raft.setVariant(FourPersonRaft.TYPE.getValue());
        var saved = new CompoundTag();
        raft.saveWithoutId(saved);
        var restored = new Boat(level, 0, 0, 0);
        restored.load(saved);
        level.addFreshEntity(restored);
        try {
            helper.assertValueEqual(restored.getBoundingBox().getXsize(), 2.75D, "The saved hull width is restored on load");
            helper.assertTrue(restored.getPickResult().is(MiteItems.FOUR_PERSON_RAFT), "Reloaded raft keeps its item and type");
            for (int i = 0; i < 4; i++) {
                var rider = helper.makeMockPlayer(GameType.SURVIVAL);
                restored.interact(rider, InteractionHand.MAIN_HAND);
                helper.assertTrue(rider.getVehicle() == restored, "Seat " + i + " admits a player");
            }
            restored.setYRot(90F);
            var seats = new HashSet<Vec3>();
            for (var rider : restored.getPassengers()) {
                var pos = restored.getPassengerRidingPosition(rider);
                var offset = pos.subtract(restored.position());
                helper.assertTrue(Math.abs(Math.abs(offset.z) - .75D) < .001, "Seats are three quarters of a block from the deck center");
                helper.assertTrue(Math.abs(Math.abs(offset.x) - .5D) < .001, "Two seat rows are one block apart");
                seats.add(pos);
            }
            helper.assertValueEqual(seats.size(), 4, "Four distinct rotated seat positions");
            var fifth = helper.makeMockPlayer(GameType.SURVIVAL);
            restored.interact(fifth, InteractionHand.MAIN_HAND);
            helper.assertFalse(fifth.isPassenger(), "The fifth passenger stays ashore");
        } finally {
            restored.ejectPassengers();
            restored.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void pumpkinPatchRetainsTheOriginalRollsAndRoundsTheActualYield(GameTestHelper helper) {
        var level = helper.getLevel();
        var origin = helper.absolutePos(new BlockPos(1, 20, 1));
        var feature = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE)
                .get(ResourceLocation.withDefaultNamespace("patch_pumpkin"));
        BlockPos singleGround = origin.below();
        for (boolean single : List.of(false, true)) {
            for (var ground : BlockPos.betweenClosed(origin.offset(-7, -1, -7), origin.offset(7, -1, 7))) {
                level.setBlock(ground, (!single || ground.equals(singleGround) ? Blocks.GRASS_BLOCK : Blocks.STONE).defaultBlockState(), 2);
                level.setBlock(ground.above(), Blocks.AIR.defaultBlockState(), 2);
            }
            var expected = RandomSource.create(42);
            var eligible = new HashSet<BlockPos>();
            for (int i = 0; i < 96; i++) {
                var p = origin.offset(expected.nextInt(8) - expected.nextInt(8), expected.nextInt(4) - expected.nextInt(4),
                        expected.nextInt(8) - expected.nextInt(8));
                if (level.getBlockState(p).is(Blocks.AIR) && level.getBlockState(p.below()).is(Blocks.GRASS_BLOCK)) eligible.add(p);
            }
            if (single) helper.assertValueEqual(eligible.size(), 1, "Fixture has exactly one valid pumpkin");
            else singleGround = eligible.iterator().next().below();
            var actual = RandomSource.create(42);
            boolean present = feature.place(level, level.getChunkSource().getGenerator(), actual, origin);
            helper.assertTrue(present == !eligible.isEmpty(), "The same sites still generate patches");
            long count = eligible.stream().filter(p -> level.getBlockState(p).is(Blocks.PUMPKIN)).count();
            helper.assertValueEqual(count, (long)Math.round(eligible.size() * 0.7F), "Round seven tenths of the actual yield");
            helper.assertValueEqual(actual.nextInt(), expected.nextInt(), "Following generation consumes the original random sequence");
        }
        helper.succeed();
    }
}
