package io.github.ningmeng123.mite.gametest;

import com.mojang.authlib.GameProfile;
import io.github.ningmeng123.mite.crafting.TimedCraftingController;
import io.github.ningmeng123.mite.crafting.TimedCraftingRecipes;
import io.github.ningmeng123.mite.crafting.TimedSmithingController;
import io.github.ningmeng123.mite.phantom.PhantomBladeRecipe;
import io.github.ningmeng123.mite.registry.MiteCreativeTabs;
import io.github.ningmeng123.mite.registry.MiteMetalBlocks;
import io.github.ningmeng123.mite.registry.MitePhantomBlades;
import io.github.ningmeng123.mite.registry.MiteUpgradeTemplates;
import io.github.ningmeng123.mite.registry.MiteWorkbenches;
import io.github.ningmeng123.mite.rules.PhantomBladeRules;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/** Loaded recipes and transactions for crafting and smithing phantom blades. @author NingMeng123 */
@GameTestHolder("mite_phantom")
@PrefixGameTestTemplate(false)
public final class PhantomBladeRecipeGameTests {
    private record ForgeRecipe(String material, Item block, int blocks) {
        private Item blade() { return MitePhantomBlades.get(material); }
    }

    @GameTest(template = "empty")
    public static void eachNonCopperBladeMatchesItsOwnBlockRecipe(GameTestHelper h) {
        var level = h.getLevel();
        var recipes = level.getRecipeManager();
        h.assertTrue(recipes.byKey(ResourceLocation.withDefaultNamespace("raw_iron_block")).isPresent(),
                "The raw iron block used for the rusted iron blade can be crafted");
        for (var forge : List.of(new ForgeRecipe("rusted_iron", Items.RAW_IRON_BLOCK, 2),
                new ForgeRecipe("gold", Items.GOLD_BLOCK, 2), new ForgeRecipe("silver", block("silver"), 2),
                new ForgeRecipe("iron", Items.IRON_BLOCK, 2), new ForgeRecipe("ancient_metal", block("ancient_metal"), 1),
                new ForgeRecipe("mithril", block("mithril"), 2), new ForgeRecipe("adamantium", block("adamantium"), 2),
                new ForgeRecipe("vibranium", block("vibranium"), 1))) {
            ItemStack base = new ItemStack(forge.block());
            base.set(DataComponents.CUSTOM_NAME, Component.literal("Named block"));
            ItemStack addition = forge.blocks() == 2 ? new ItemStack(forge.block()) : ItemStack.EMPTY;
            var input = new SmithingRecipeInput(template(), base, addition);
            var id = id(forge.material());
            var matches = recipes.getRecipesFor(RecipeType.SMITHING, input, level);
            h.assertValueEqual(matches.stream().map(holder -> holder.id()).toList(), List.of(id),
                    "The correct block and quantity select exactly the intended phantom blade");
            var recipe = matches.getFirst().value();
            h.assertTrue(ItemStack.matches(recipe.assemble(input, level.registryAccess()), new ItemStack(forge.blade())),
                    "The result has the target blade's default name, stack limit and fire resistance");
            h.assertFalse(recipe.matches(new SmithingRecipeInput(ItemStack.EMPTY, base, addition), level), "The template is required");
            h.assertFalse(recipe.matches(new SmithingRecipeInput(template(), new ItemStack(MitePhantomBlades.get("copper")), addition), level),
                    "An existing blade cannot replace the metal block");
            ItemStack wrongAddition = forge.blocks() == 2 ? ItemStack.EMPTY : new ItemStack(forge.block());
            h.assertFalse(recipe.matches(new SmithingRecipeInput(template(), base, wrongAddition), level), "The right slot must match the recipe");
            h.assertTrue(TimedCraftingRecipes.get(id) == null, "Only the copper recipe has a workbench manufacturing rule");
        }
        for (var profile : PhantomBladeRules.profiles()) {
            ItemStack core = new ItemStack(MitePhantomBlades.get(profile.material()));
            h.assertValueEqual(core.getMaxStackSize(), 1, "Passive cores are nonstackable");
            h.assertTrue(MiteCreativeTabs.group(core.getItem()) == MiteCreativeTabs.Group.COMBAT,
                    "Every material appears in the combat creative tab");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void copperStillConsumesEightCopperSwordsAndOneCopperBlockAtTheWorkbench(GameTestHelper h) {
        var pos = h.absolutePos(new BlockPos(2, 2, 2));
        try (Session session = new Session(h)) {
            ServerPlayer player = session.player;
            player.moveTo(pos.getCenter().add(0, 1, 1));
            h.getLevel().setBlockAndUpdate(pos, MiteWorkbenches.TABLES.get("copper").get().defaultBlockState());
            CraftingMenu menu = new CraftingMenu(1, player.getInventory(), ContainerLevelAccess.create(h.getLevel(), pos));
            player.containerMenu = menu;
            List<ItemStack> ring = new ArrayList<>();
            for (int slot = 0; slot < 9; slot++) {
                ring.add(new ItemStack(slot == 4 ? Items.COPPER_BLOCK : MitePhantomBlades.sword("copper")));
            }
            var recipe = (PhantomBladeRecipe) h.getLevel().getRecipeManager().byKey(id("copper")).orElseThrow().value();
            h.assertTrue(recipe.matches(CraftingInput.of(3, 3, ring), h.getLevel()), "The copper ring remains a shaped recipe");
            for (int missing = 0; missing < 9; missing++) {
                List<ItemStack> incomplete = new ArrayList<>(ring);
                incomplete.set(missing, ItemStack.EMPTY);
                h.assertFalse(recipe.matches(CraftingInput.of(3, 3, incomplete), h.getLevel()), "All nine copper inputs are required");
            }
            for (int slot = 0; slot < 9; slot++) menu.getSlot(slot + 1).set(ring.get(slot));
            h.assertTrue(menu.getSlot(0).getItem().is(MitePhantomBlades.get("copper")), "The copper workbench previews the blade");
            TimedCraftingTestSupport.craftOne(h, player, menu, ClickType.PICKUP);
            h.assertValueEqual(player.getInventory().countItem(MitePhantomBlades.get("copper")), 1, "One copper blade reaches the inventory");
            for (int slot = 0; slot <= 9; slot++) h.assertTrue(menu.getSlot(slot).getItem().isEmpty(), "The recipe consumes the whole grid");
        } finally {
            h.getLevel().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void smithingCompletesAfterTheTimerAndConsumesOnlyTheRequiredBlocks(GameTestHelper h) {
        var pos = h.absolutePos(new BlockPos(2, 2, 2));
        h.getLevel().setBlockAndUpdate(pos, Blocks.SMITHING_TABLE.defaultBlockState());
        try (Session session = new Session(h)) {
            ServerPlayer player = session.player;
            player.moveTo(pos.getCenter().add(0, 1, 1));
            for (var forge : List.of(new ForgeRecipe("iron", Items.IRON_BLOCK, 2),
                    new ForgeRecipe("ancient_metal", block("ancient_metal"), 1), new ForgeRecipe("vibranium", block("vibranium"), 1))) {
                SmithingMenu menu = new SmithingMenu(1, player.getInventory(), ContainerLevelAccess.create(h.getLevel(), pos));
                player.containerMenu = menu;
                menu.getSlot(SmithingMenu.TEMPLATE_SLOT).set(template());
                menu.getSlot(SmithingMenu.BASE_SLOT).set(new ItemStack(forge.block(), 2));
                if (forge.blocks() == 2) {
                    h.assertTrue(menu.getSlot(SmithingMenu.RESULT_SLOT).getItem().isEmpty(), "Two blocks in the middle leave the right slot unfunded");
                    player.getInventory().setItem(0, new ItemStack(forge.block(), 2));
                    int hotbarSlot = menu.findSlot(player.getInventory(), 0).orElseThrow();
                    menu.quickMoveStack(player, hotbarSlot);
                    h.assertValueEqual(menu.getSlot(SmithingMenu.ADDITIONAL_SLOT).getItem().getCount(), 2,
                            "Shift-clicking a second stack supplies the right slot");
                }
                h.assertTrue(menu.getSlot(SmithingMenu.RESULT_SLOT).getItem().is(forge.blade()), "The normal smithing table previews the correct blade");
                boolean toInventory = forge.blocks() == 2;
                menu.clicked(SmithingMenu.RESULT_SLOT, 0, toInventory ? ClickType.QUICK_MOVE : ClickType.PICKUP, player);
                int period = TimedSmithingController.period(player, menu);
                h.assertTrue(period > 0 && TimedSmithingController.isActive(player), "A previewed blade requires smithing time");
                for (int tick = 1; tick < period; tick++) TimedSmithingController.tick(player);
                h.assertTrue(menu.getCarried().isEmpty() && player.getInventory().countItem(forge.blade()) == 0,
                        "The recipe cannot complete early");
                h.assertValueEqual(menu.getSlot(SmithingMenu.BASE_SLOT).getItem().getCount(), 2, "The material stays in place while forging");
                TimedSmithingController.tick(player);
                if (toInventory) {
                    h.assertValueEqual(player.getInventory().countItem(forge.blade()), 1, "Shift-click puts one finished blade in the inventory");
                } else {
                    h.assertTrue(ItemStack.matches(menu.getCarried(), new ItemStack(forge.blade())), "A regular click puts one finished blade on the cursor");
                }
                h.assertTrue(menu.getSlot(SmithingMenu.TEMPLATE_SLOT).getItem().isEmpty(), "One template is consumed");
                h.assertValueEqual(menu.getSlot(SmithingMenu.BASE_SLOT).getItem().getCount(), 1, "One block is consumed from the middle slot");
                h.assertValueEqual(menu.getSlot(SmithingMenu.ADDITIONAL_SLOT).getItem().getCount(), forge.blocks() - 1,
                        "The right slot is charged only when required");
                h.assertTrue(menu.getSlot(SmithingMenu.RESULT_SLOT).getItem().isEmpty(), "The consumed template clears the result");
            }
        } finally {
            h.getLevel().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
        h.succeed();
    }

    private static ResourceLocation id(String material) {
        return ResourceLocation.fromNamespaceAndPath("mite", material + "_phantom_blade");
    }

    private static Item block(String material) {
        return MiteMetalBlocks.STORAGE.get(material).get().asItem();
    }

    private static ItemStack template() {
        return new ItemStack(MiteUpgradeTemplates.UPGRADE_TEMPLATE.get());
    }
    private static final class Session implements AutoCloseable {
        final ServerPlayer player;
        final EmbeddedChannel channel;

        Session(GameTestHelper h) {
            var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "mite-phantom-recipe"), false);
            player = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), cookie.gameProfile(), cookie.clientInformation());
            var connection = new Connection(PacketFlow.SERVERBOUND);
            channel = new EmbeddedChannel(connection);
            NetworkRegistry.configureMockConnection(connection);
            player.server.getPlayerList().placeNewPlayer(connection, player, cookie);
            player.setGameMode(GameType.SURVIVAL);
            player.setNoGravity(true);
            player.setInvulnerable(true);
            player.getFoodData().setFoodLevel(6);
            player.getInventory().clearContent();
        }

        @Override
        public void close() {
            TimedCraftingController.forget(player);
            TimedSmithingController.cancel(player);
            player.server.getPlayerList().remove(player);
            channel.finishAndReleaseAll();
        }
    }
}
