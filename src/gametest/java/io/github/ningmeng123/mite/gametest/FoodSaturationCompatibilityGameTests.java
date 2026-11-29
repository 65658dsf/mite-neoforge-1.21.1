package io.github.ningmeng123.mite.gametest;

import io.github.ningmeng123.mite.client.AppleSkinNutritionView;
import io.github.ningmeng123.mite.registry.MiteFoods;
import io.github.ningmeng123.mite.survival.DualFoodData;
import io.github.ningmeng123.mite.survival.NutritionState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Food values shown in AppleSkin track the reserves that actually change. @author NingMeng123 */
@GameTestHolder("mite")
@PrefixGameTestTemplate(false)
public final class FoodSaturationCompatibilityGameTests {
    private FoodSaturationCompatibilityGameTests() {}

    @GameTest(template = "empty")
    public static void breadAndBakedPotatoRestoreSaturationAndSpendItFirst(GameTestHelper helper) {
        for (Item item : new Item[]{Items.BREAD, Items.BAKED_POTATO}) {
            Player player = player(helper);
            ItemStack serving = new ItemStack(item, 2);
            int nutrition = item == Items.BREAD ? 8 : 6;
            helper.assertValueEqual(serving.get(DataComponents.FOOD).nutrition(), 2,
                    "Food preview restores two hunger points: " + item);
            helper.assertValueEqual(serving.get(DataComponents.FOOD).saturation(), 2F,
                    "Food properties report the actual saturation gain: " + item);
            helper.assertValueEqual(AppleSkinNutritionView.previewGain(player, serving), 2F,
                    "AppleSkin forecasts the same two points of saturation and satiation: " + item);
            ItemStack remaining = serving.finishUsingItem(helper.getLevel(), player);
            helper.assertValueEqual(remaining.getCount(), 1, "The actual player consumes only one serving: " + item);
            assertReserves(helper, player, 2, nutrition);
            helper.assertValueEqual(AppleSkinNutritionView.current(player), 2F,
                    "The gold layer displays the just-restored saturation: " + item);
            for (int saturation = 1; saturation >= 0; saturation--) {
                player.getFoodData().addExhaustion(4F);
                player.getFoodData().tick(player);
                helper.assertValueEqual(AppleSkinNutritionView.current(player), (float) saturation,
                        "Each exhaustion deduction removes one gold point: " + item);
                assertReserves(helper, player, 2, nutrition);
            }
            player.getFoodData().addExhaustion(4F);
            player.getFoodData().tick(player);
            assertReserves(helper, player, 1, nutrition - 1);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void allMilkContainersKeepNutritionFourWhenSatiationIsZero(GameTestHelper helper) {
        Item[] milk = {Items.MILK_BUCKET, MiteFoods.get("copper_milk_bucket"), MiteFoods.get("silver_milk_bucket"),
                MiteFoods.get("gold_milk_bucket"), MiteFoods.get("mithril_milk_bucket"),
                MiteFoods.get("adamantium_milk_bucket"), MiteFoods.get("ancient_metal_milk_bucket")};
        Item[] empty = {Items.BUCKET, MiteFoods.get("copper_bucket"), MiteFoods.get("silver_bucket"),
                MiteFoods.get("gold_bucket"), MiteFoods.get("mithril_bucket"),
                MiteFoods.get("adamantium_bucket"), MiteFoods.get("ancient_metal_bucket")};
        for (int index = 0; index < milk.length; index++) {
            Player player = player(helper);
            ItemStack serving = new ItemStack(milk[index]);
            helper.assertValueEqual(serving.get(DataComponents.FOOD).saturation(), 0F,
                    "Every source milk bucket reports zero actual saturation gain");
            ItemStack returned = serving.finishUsingItem(helper.getLevel(), player);
            assertReserves(helper, player, 0, 4);
            helper.assertValueEqual(player.getFoodData().getSaturationLevel(), 0F,
                    "Nutrition four survives independently of satiation zero without a third reserve");
            helper.assertTrue(returned.is(empty[index]) && returned.getCount() == 1,
                    "Each accepted milk serving returns exactly its own empty vessel");
            player.getFoodData().addExhaustion(4F);
            player.getFoodData().tick(player);
            assertReserves(helper, player, 0, 3);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void wheatSeedExceptionAddsOnlyOneBufferWhileLaterCheeseNutritionIsAppliedOnce(GameTestHelper helper) {
        Player player = player(helper);
        player.getFoodData().setFoodLevel(4);
        ((DualFoodData) player.getFoodData()).mite$setNutrition(3);
        NutritionState.set(player, new NutritionState(1, 0, 0, 0, 0, -1));
        new ItemStack(Items.WHEAT_SEEDS).finishUsingItem(helper.getLevel(), player);
        assertReserves(helper, player, 4, 3);
        helper.assertValueEqual(player.getFoodData().getSaturationLevel(), 1F,
                "The previously requested seed exception supplies one separate buffer, not a copy of nutrition");
        helper.assertValueEqual(AppleSkinNutritionView.current(player), 1F,
                "Only the one native saturation point appears in the gold layer");
        helper.assertValueEqual(NutritionState.get(player).protein(), 0,
                "The seed still supplies no protein or other source micronutrients");
        new ItemStack(MiteFoods.CHEESE.get()).finishUsingItem(helper.getLevel(), player);
        assertReserves(helper, player, 7, 6);
        helper.assertValueEqual(player.getFoodData().getSaturationLevel(), 4F,
                "Cheese adds its three saturation points to the existing seed point");
        helper.assertValueEqual(NutritionState.get(player).protein(), 24000,
                "Cheese nutrition is applied exactly once to protein as well");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void driedKelpAddsHalfSaturationAndExactlyOneHundredPlantNutrients(GameTestHelper helper) {
        Player player = player(helper);
        player.getFoodData().setFoodLevel(4);
        ((DualFoodData) player.getFoodData()).mite$setNutrition(3);
        player.getFoodData().setSaturation(0.25F);
        NutritionState.set(player, new NutritionState(1, 1000, 2000, 4000, 0, -1));

        ItemStack serving = new ItemStack(Items.DRIED_KELP, 2);
        var metadata = serving.get(DataComponents.FOOD);
        helper.assertValueEqual(metadata.nutrition(), 0, "Dried kelp previews zero hunger gain");
        helper.assertValueEqual(metadata.saturation(), 0.5F, "Dried kelp previews exactly half a point of saturation");
        helper.assertValueEqual(AppleSkinNutritionView.previewGain(player, serving), 0.5F,
                "AppleSkin forecasts the same fractional gain as actual ingestion");
        ItemStack remaining = serving.finishUsingItem(helper.getLevel(), player);

        helper.assertValueEqual(remaining.getCount(), 1, "The actual player consumes one piece of dried kelp");
        assertReserves(helper, player, 4, 3);
        helper.assertValueEqual(player.getFoodData().getSaturationLevel(), 0.75F,
                "Dried kelp adds exactly half a point to the actual saturation reserve");
        helper.assertValueEqual(NutritionState.get(player), new NutritionState(1, 1000, 2000, 4100, 0, -1),
                "Only plant nutrients increase, by exactly 100");

        player.getFoodData().setSaturation(3.75F);
        helper.assertValueEqual(AppleSkinNutritionView.previewGain(player, remaining), 0.25F,
                "AppleSkin caps the gold preview by the player's satiation");
        remaining.finishUsingItem(helper.getLevel(), player);
        helper.assertValueEqual(player.getFoodData().getSaturationLevel(), 4F,
                "The existing saturation cap still applies to dried kelp");
        helper.assertValueEqual(NutritionState.get(player).plants(), 4200, "A capped serving still supplies plant nutrients");
        helper.succeed();
    }

    private static Player player(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.experienceLevel = 35;
        player.getFoodData().setFoodLevel(0);
        ((DualFoodData) player.getFoodData()).mite$setNutrition(0);
        player.getFoodData().setSaturation(0F);
        player.getInventory().clearContent();
        return player;
    }

    private static void assertReserves(GameTestHelper helper, Player player, int satiation, int nutrition) {
        helper.assertValueEqual(player.getFoodData().getFoodLevel(), satiation, "Source satiation");
        helper.assertValueEqual(((DualFoodData) player.getFoodData()).mite$getNutrition(), nutrition,
                "Source nutrition, independent of satiation and display metadata");
    }
}
