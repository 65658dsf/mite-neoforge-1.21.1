package io.github.ningmeng123.mite.gametest;

import io.github.ningmeng123.mite.crafting.TimedCraftingController;
import io.github.ningmeng123.mite.integration.jei.WorkbenchJeiRecipes;
import io.github.ningmeng123.mite.registry.MiteFletchingTables;
import io.github.ningmeng123.mite.registry.MiteRangedItems;
import io.github.ningmeng123.mite.registry.MiteWorkbenches;
import io.github.ningmeng123.mite.rules.R196RangedRules;
import io.github.ningmeng123.mite.rules.R196RangedRules.Material;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Workstation, transaction, projectile and recipe-view checks. @author NingMeng123 */
@GameTestHolder("mite_fletching")
@PrefixGameTestTemplate(false)
public final class FletchingGameTests {
    private FletchingGameTests() {}

    @GameTest(template = "empty")
    public static void realFletchingMenusRequireTheMatchingTierAndConsumeOneBatch(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.getFoodData().setFoodLevel(6);
        player.getInventory().clearContent();
        try {
            CraftingMenu workbench = open(helper, player, MiteWorkbenches.TABLES.get("vibranium").get());
            loadArrow(workbench, Material.FLINT);
            helper.assertTrue(workbench.getSlot(0).getItem().isEmpty(), "Even the best normal workbench cannot make flint arrows");

            CraftingMenu lowest = open(helper, player, Blocks.FLETCHING_TABLE);
            loadArrow(lowest, Material.FLINT);
            helper.assertTrue(lowest.getSlot(0).getItem().is(Items.ARROW), "The existing fletching table makes flint arrows");
            loadArrow(lowest, Material.OBSIDIAN);
            helper.assertTrue(lowest.getSlot(0).getItem().isEmpty(), "The entry table cannot work obsidian");
            lowest.getSlot(2).set(new ItemStack(Items.OAK_PLANKS));
            lowest.getSlot(5).set(new ItemStack(Items.OAK_PLANKS));
            lowest.getSlot(8).set(ItemStack.EMPTY);
            helper.assertTrue(lowest.getSlot(0).getItem().isEmpty(), "Non-ammunition recipes cannot use the fletching menu");
            for (int slot = 1; slot <= 9; slot++) {
                lowest.getSlot(slot).set(slot == 5 ? PotionContents.createItemStack(Items.LINGERING_POTION, Potions.POISON)
                        : new ItemStack(Items.ARROW));
            }
            ItemStack tipped = lowest.getSlot(0).getItem();
            helper.assertTrue(tipped.is(Items.TIPPED_ARROW) && tipped.getCount() == 8
                            && tipped.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.POISON),
                    "The entry table makes the native batch of poison arrows");

            for (Material material : Material.values()) {
                if (!material.hasCraftableArrow() || material == Material.FLINT) continue;
                CraftingMenu matching = open(helper, player, MiteFletchingTables.TABLES.get(material.id).get());
                loadArrow(matching, material);
                helper.assertTrue(matching.getSlot(0).getItem().is(MiteRangedItems.arrow(material)),
                        "A matching fletching table previews the correct arrow: " + material.id);
            }

            CraftingMenu adamantium = open(helper, player, MiteFletchingTables.TABLES.get("adamantium").get());
            loadArrow(adamantium, Material.VIBRANIUM);
            helper.assertTrue(adamantium.getSlot(0).getItem().isEmpty(), "Adamantium cannot fletch vibranium");
            CraftingMenu vibranium = open(helper, player, MiteFletchingTables.TABLES.get("vibranium").get());
            loadArrow(vibranium, Material.FLINT);
            helper.assertTrue(vibranium.getSlot(0).getItem().is(Items.ARROW), "Higher tiers accept lower-tier ammunition");
            loadArrow(vibranium, Material.VIBRANIUM);
            TimedCraftingTestSupport.craftOne(helper, player, vibranium, ClickType.PICKUP);
            helper.assertValueEqual(player.getInventory().countItem(MiteRangedItems.arrow(Material.VIBRANIUM)), 1,
                    "One vibranium arrow reaches the inventory");
            for (int slot : new int[]{0, 2, 5, 8}) {
                helper.assertTrue(vibranium.getSlot(slot).getItem().isEmpty(), "One batch consumes the three ingredients");
            }
        } finally {
            player.closeContainer();
            TimedCraftingController.forget(player);
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void loreReportsTheNativeProjectileDamage(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (Material material : Material.values()) {
            ItemStack arrow = new ItemStack(MiteRangedItems.arrow(material));
            helper.assertTrue(arrow.is(ItemTags.ARROWS), "Material ammunition is tagged for native launchers");
            assertDamageLore(helper, arrow, material.arrowDamage());
            var projectile = ((ArrowItem) arrow.getItem()).createArrow(helper.getLevel(), arrow, player, new ItemStack(Items.BOW));
            helper.assertValueEqual(projectile.getBaseDamage(), (double) material.arrowDamage(), "The projectile uses the displayed base value");
        }
        for (var arrow : List.of(new ItemStack(Items.SPECTRAL_ARROW),
                PotionContents.createItemStack(Items.TIPPED_ARROW, Potions.POISON))) {
            assertDamageLore(helper, arrow, R196RangedRules.DEFAULT_ARROW_DAMAGE);
            var projectile = ((ArrowItem) arrow.getItem()).createArrow(helper.getLevel(), arrow, player, new ItemStack(Items.BOW));
            helper.assertValueEqual(projectile.getBaseDamage(), (double) R196RangedRules.DEFAULT_ARROW_DAMAGE,
                    "Special ammunition retains its default projectile coefficient");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void arrowPagesUseOnlyFletchingTablesIncludingPotionVariants(GameTestHelper helper) {
        var pages = WorkbenchJeiRecipes.groupedIndex(helper.getLevel()).recipes();
        var profiles = WorkbenchJeiRecipes.profiles();
        var arrows = pages.stream().filter(page -> page.output().getItem() instanceof ArrowItem).toList();
        helper.assertValueEqual(profiles.values().stream().filter(WorkbenchJeiRecipes.Profile::fletching).count(), 10L,
                "The original table and nine material tiers are visible to JEI");
        helper.assertTrue(arrows.stream().allMatch(page -> profiles.get(page.workstationId()).fletching()
                        && page.compatibleWorkstations().stream().allMatch(id -> profiles.get(id).fletching())),
                "Arrow recipes never offer ordinary workbenches as catalysts");
        helper.assertTrue(arrows.stream().anyMatch(page -> page.output().is(Items.SPECTRAL_ARROW)
                && page.workstationId().equals("minecraft:fletching_table")), "Spectral arrows use the entry-level table");
        helper.assertTrue(arrows.stream().anyMatch(page -> page.output().is(Items.TIPPED_ARROW)
                && page.inputs().get(4).getFirst().getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.POISON)
                && page.output().getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.POISON)),
                "The lingering potion and finished arrows preserve the same potion in the page");
        helper.assertTrue(arrows.stream().anyMatch(page -> page.output().is(MiteRangedItems.arrow(Material.VIBRANIUM))
                        && page.compatibleWorkstations().equals(List.of("mite:vibranium_fletching_table"))),
                "Vibranium has exactly one compatible table");
        helper.succeed();
    }

    private static CraftingMenu open(GameTestHelper helper, ServerPlayer player, Block table) {
        player.closeContainer();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        var state = table.defaultBlockState();
        helper.getLevel().setBlockAndUpdate(pos, state);
        player.moveTo(pos.getCenter().add(0, 1, 1));
        state.useWithoutItem(helper.getLevel(), player, new BlockHitResult(pos.getCenter(), Direction.UP, pos, false));
        helper.assertTrue(player.containerMenu instanceof CraftingMenu && player.containerMenu.stillValid(player),
                "Interacting with the real table opens its crafting menu");
        return (CraftingMenu) player.containerMenu;
    }

    private static void loadArrow(CraftingMenu menu, Material material) {
        menu.getSlot(2).set(new ItemStack(MiteRangedItems.arrowhead(material)));
        menu.getSlot(5).set(new ItemStack(Items.STICK));
        menu.getSlot(8).set(new ItemStack(Items.FEATHER));
    }

    private static void assertDamageLore(GameTestHelper helper, ItemStack arrow, float expected) {
        var line = arrow.get(DataComponents.LORE).lines().getFirst();
        helper.assertTrue(line.getContents() instanceof TranslatableContents contents
                        && contents.getKey().equals("item.mite.arrow.damage")
                        && Float.parseFloat(contents.getArgs()[0].toString()) == expected,
                "The translatable lore reports the same base projectile damage");
    }
}
