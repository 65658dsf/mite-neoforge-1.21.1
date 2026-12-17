package io.github.ningmeng123.mite.gametest;

import io.github.ningmeng123.mite.enchantment.EnduranceActions;
import io.github.ningmeng123.mite.survival.PlacementCosts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Registry and material-family checks for placement exhaustion. @author NingMeng123 */
@GameTestHolder("mite")
@PrefixGameTestTemplate(false)
public final class PlacementCostGameTests {
    private PlacementCostGameTests() {}

    @GameTest(template = "empty")
    public static void allRegisteredBlockItemsChargeTheirBoundedPlacementCost(GameTestHelper h) {
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var pos = h.absolutePos(new BlockPos(1, 1, 1));
        for (var entry : BuiltInRegistries.ITEM) {
            if (!(entry instanceof BlockItem item)) continue;
            float cost = PlacementCosts.exhaustion(item, h.getLevel(), pos);
            h.assertTrue(cost >= 0F && cost <= 20F, "R196 placement bounds for " + item);
            player.getFoodData().setExhaustion(0F);
            EnduranceActions.placing(player, item, pos);
            h.assertTrue(Math.abs(player.getFoodData().getExhaustionLevel() - cost) < .00001F,
                    "No additional multiplier on placement for " + item);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void materialTagsStaySeparateFromGenericShapesAndExactSourcePrices(GameTestHelper h) {
        for (var holder : BuiltInRegistries.ITEM.getTagOrEmpty(ItemTags.WOODEN_FENCES))
            expect(h, .4F, holder.value());
        expect(h, .4F, Items.SPRUCE_FENCE, Items.CHERRY_SLAB, Items.BAMBOO_MOSAIC_SLAB);
        expect(h, .8F, Items.ACACIA_PLANKS, Items.BAMBOO_MOSAIC, Items.WARPED_STAIRS, Items.BIRCH_TRAPDOOR);
        expect(h, .25F, Items.SPRUCE_DOOR, Items.MANGROVE_DOOR);
        expect(h, .1F, Items.WARPED_HANGING_SIGN, Items.DARK_OAK_SIGN, Items.GREEN_STAINED_GLASS_PANE);
        expect(h, 2F, Items.NETHER_BRICK_FENCE, Items.OAK_FENCE_GATE, Items.COPPER_DOOR, Items.SMOKER);
        expect(h, 4F, Items.IRON_DOOR);
        expect(h, 5F, Items.IRON_BARS);
        expect(h, 1.2F, Items.QUARTZ_SLAB, Items.SANDSTONE_SLAB, Items.SMOOTH_STONE_SLAB);
        expect(h, .75F, Items.ANDESITE_SLAB);
        expect(h, 1.75F, Items.COBBLED_DEEPSLATE_SLAB);
        expect(h, 1.5F, Items.COBBLESTONE_WALL, Items.MOSSY_COBBLESTONE_WALL);
        expect(h, 1.125F, Items.ANDESITE_WALL);
        expect(h, 2.4F, Items.OBSIDIAN, Items.CRYING_OBSIDIAN);
        expect(h, 1.6F, Items.CRAFTING_TABLE, Items.FLETCHING_TABLE, Items.SMITHING_TABLE,
                BuiltInRegistries.ITEM.get(ResourceLocation.parse("mite:flint_crafting_table")));
        expect(h, .2F, Items.CHEST, Items.BARREL);
        expect(h, 20F, Items.ENDER_CHEST, Items.NETHERITE_BLOCK);
        expect(h, 0F, Items.BEDROCK, Items.WHEAT_SEEDS, Items.TORCH);
        h.succeed();
    }

    private static void expect(GameTestHelper h, float expected, Item... items) {
        var pos = h.absolutePos(new BlockPos(1, 1, 1));
        for (Item item : items) {
            float actual = PlacementCosts.exhaustion((BlockItem)item, h.getLevel(), pos);
            h.assertTrue(Math.abs(actual - expected) < .00001F, item + " expected " + expected + ", got " + actual);
        }
    }
}
