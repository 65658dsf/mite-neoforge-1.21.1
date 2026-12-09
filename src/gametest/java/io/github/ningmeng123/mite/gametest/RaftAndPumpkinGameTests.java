package io.github.ningmeng123.mite.gametest;

import io.github.ningmeng123.mite.entity.FourPersonRaft;
import io.github.ningmeng123.mite.registry.MiteItems;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercise the actual registry entries, seats and recipe. @author NingMeng123 */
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
        raft.setVariant(FourPersonRaft.TYPE.getValue());
        var saved = new CompoundTag();
        raft.saveWithoutId(saved);
        var restored = new Boat(level, 0, 0, 0);
        restored.load(saved);
        level.addFreshEntity(restored);
        try {
            helper.assertTrue(restored.getPickResult().is(MiteItems.FOUR_PERSON_RAFT), "Reloaded raft keeps its item and type");
            for (int i = 0; i < 4; i++) {
                var rider = helper.makeMockPlayer(GameType.SURVIVAL);
                restored.interact(rider, InteractionHand.MAIN_HAND);
                helper.assertTrue(rider.getVehicle() == restored, "Seat " + i + " admits a player");
            }
            restored.setYRot(90F);
            var seats = new HashSet<Vec3>();
            for (var rider : restored.getPassengers()) seats.add(restored.getPassengerRidingPosition(rider));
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

}
