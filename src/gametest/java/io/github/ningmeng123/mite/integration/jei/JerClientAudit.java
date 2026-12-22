package io.github.ningmeng123.mite.integration.jei;

import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.item.RemovedDiamondEquipment;
import io.github.ningmeng123.mite.registry.MiteFoodPlants;
import io.github.ningmeng123.mite.registry.MiteFoods;
import io.github.ningmeng123.mite.worldgen.UnderworldVaultLoot;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import jeresources.entry.VillagerEntry;
import jeresources.jei.JEIConfig;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

/** Opt in with -PmiteJerAudit=true and put the desired optional mods in the isolated run's mods folder. @author NingMeng123 */
@EventBusSubscriber(modid = Mite.MOD_ID, value = Dist.CLIENT)
public final class JerClientAudit {
    private static boolean started, done;
    private static int ticks;
    private static int frames, page;
    private JerClientAudit() {}

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("mite.jerAudit") || done) return;
        var client = Minecraft.getInstance();
        if (client.getOverlay() != null) return;
        if (!started) {
            if (client.screen instanceof AccessibilityOnboardingScreen screen) { screen.onClose(); return; }
            if (!(client.screen instanceof TitleScreen) || client.level != null || client.getConnection() != null) return;
            started = true;
            client.options.pauseOnLostFocus = false;
            client.options.renderDistance().set(2);
            client.options.simulationDistance().set(5);
            String name = "jer-audit-" + System.currentTimeMillis();
            client.createWorldOpenFlows().createFreshLevel(name, new LevelSettings(name, GameType.CREATIVE, false,
                    Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT), new WorldOptions(196L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                            .value().createWorldDimensions(), client.screen);
            return;
        }
        if (client.level == null || client.player == null || ++ticks < 60) return;
        if (page > 0) return;
        try {
            if (ModList.get().isLoaded("jei") && !Checks.run()) {
                if (ticks < 1800) return;
                throw new AssertionError("Missing JEI runtime");
            }
            if (ModList.get().isLoaded("jeresources")) {
                Checks.show(++page);
                return;
            }
            finish(client);
        } catch (Throwable failure) {
            done = true;
            Mite.LOGGER.error("JER audit failed", failure);
            client.stop();
        }
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
        if (done || page == 0 || ++frames < 8) return;
        var client = Minecraft.getInstance();
        try {
            frames = 0;
            Checks.capture(client, page);
            if (page == 4) finish(client);
            else Checks.show(++page);
        } catch (Throwable failure) {
            done = true;
            Mite.LOGGER.error("JER render audit failed", failure);
            client.stop();
        }
    }

    private static void finish(Minecraft client) {
        Mite.LOGGER.info("JER audit passed. JER={}, Extreme={}", ModList.get().isLoaded("jeresources"), ModList.get().isLoaded("modern_ite"));
        done = true;
        client.stop();
    }

    private static final class Checks {
        static void show(int index) {
            var runtime = mezz.jei.common.Internal.getOptionalJeiRuntime().orElseThrow();
            var manager = runtime.getRecipeManager();
            var gui = runtime.getRecipesGui();
            boolean extreme = ModList.get().isLoaded("modern_ite");
            switch (index) {
                case 1 -> {
                    var type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(extreme ? "modern_ite:skeleton_blaze" : "mite:longdead"));
                    gui.showRecipes(manager.getRecipeCategory(JEIConfig.MOB_TYPE), manager.createRecipeLookup(JEIConfig.MOB_TYPE)
                            .get().filter(e -> e.getEntity().getType() == type).toList(), List.of());
                }
                case 2 -> gui.showRecipes(manager.getRecipeCategory(JEIConfig.DUNGEON_TYPE), manager.createRecipeLookup(JEIConfig.DUNGEON_TYPE)
                        .get().filter(e -> e.getName().equals("mite.jer.underworld_dungeon")).toList(), List.of());
                case 3 -> gui.showRecipes(manager.getRecipeCategory(JEIConfig.PLANT_TYPE),
                        output(runtime, JEIConfig.PLANT_TYPE, MiteFoods.LEMON.get()), List.of());
                case 4 -> {
                    var focus = runtime.getJeiHelpers().getFocusFactory().createFocus(RecipeIngredientRole.OUTPUT, VanillaTypes.ITEM_STACK,
                            new ItemStack(item(extreme ? "mite:mithril_ingot" : "mite:copper_sword")));
                    var rows = manager.createRecipeLookup(JEIConfig.VILLAGER_TYPE).limitFocus(List.of(focus)).get()
                            .filter(e -> e instanceof VillagerEntry v && v.getProfession() == VillagerProfession.WEAPONSMITH).toList();
                    check(!rows.isEmpty(), "Weaponsmith focus");
                    gui.showRecipes(manager.getRecipeCategory(JEIConfig.VILLAGER_TYPE), rows, List.of(focus));
                }
                default -> throw new AssertionError(index);
            }
        }

        static void capture(Minecraft client, int index) throws java.io.IOException {
            check(client.screen == mezz.jei.common.Internal.getOptionalJeiRuntime().orElseThrow().getRecipesGui(), "Wrong recipe screen");
            try (var image = Screenshot.takeScreenshot(client.getMainRenderTarget())) {
                image.writeToFile(Path.of("jer-page-" + index + ".png"));
            }
        }

        static boolean run() {
            var runtime = mezz.jei.common.Internal.getOptionalJeiRuntime();
            if (runtime.isEmpty()) return false;
            check(net.minecraft.client.resources.language.I18n.exists("mite.jer.stock"), "Missing JER translations");
            if (ModList.get().isLoaded("jeresources")) inspect(runtime.get());
            return true;
        }

        private static <T> List<T> output(IJeiRuntime runtime, RecipeType<T> type, Item item) {
            var focus = runtime.getJeiHelpers().getFocusFactory().createFocus(RecipeIngredientRole.OUTPUT,
                    VanillaTypes.ITEM_STACK, new ItemStack(item));
            var rows = runtime.getRecipeManager().createRecipeLookup(type).limitFocus(List.of(focus)).get().toList();
            check(!rows.isEmpty(), "No indexed results for " + item + " in " + type);
            return rows;
        }

        private static void inspect(IJeiRuntime runtime) {
            var manager = runtime.getRecipeManager();
            var mobs = manager.createRecipeLookup(JEIConfig.MOB_TYPE).get().toList();
            var chests = manager.createRecipeLookup(JEIConfig.DUNGEON_TYPE).get().toList();
            var plants = manager.createRecipeLookup(JEIConfig.PLANT_TYPE).get().toList();
            var villagers = manager.createRecipeLookup(JEIConfig.VILLAGER_TYPE).get().toList();
            var covered = mobs.stream().map(m -> m.getEntity().getType()).collect(Collectors.toSet());
            int species = 0;
            for (var type : BuiltInRegistries.ENTITY_TYPE) {
                var key = BuiltInRegistries.ENTITY_TYPE.getKey(type);
                if (type.getCategory() == MobCategory.MISC || !Set.of("mite", "modern_ite").contains(key.getNamespace())) continue;
                check(covered.contains(type), "Missing " + key);
                species++;
            }
            Mite.LOGGER.info("JER audit visible pages: mobs={} ({} custom species), chests={}, plants={}, traders={}",
                    mobs.size(), species, chests.size(), plants.size(), villagers.size());
            for (var mob : mobs) for (var drop : mob.getDrops()) for (var text : drop.getTooltipText()) {
                var line = text.getString();
                check(!line.contains("mite.jer.") && !line.contains("Format error"), "Invalid drop condition " + line);
            }
            output(runtime, JEIConfig.MOB_TYPE, item("mite:rusted_iron_arrow"));
            output(runtime, JEIConfig.MOB_TYPE, item("mite:ancient_metal_arrow"));
            output(runtime, JEIConfig.PLANT_TYPE, MiteFoods.LEMON.get());
            output(runtime, JEIConfig.PLANT_TYPE, MiteFoods.ONION.get());
            output(runtime, JEIConfig.PLANT_TYPE, MiteFoods.BLUEBERRIES.get());
            check(output(runtime, JEIConfig.DUNGEON_TYPE, MiteFoodPlants.LEMON_SEEDS.get()).size() == 7, "Dungeon and house seed sources");
            check(chests.stream().anyMatch(c -> c.getName().equals("mite.jer.underworld_vault") && c.amountOfItems(null) > 5), "Empty vault");
            check(chests.stream().noneMatch(c -> c.containsItem(new ItemStack(Items.DIAMOND_SWORD))), "Retired chest equipment");
            try (var bundled = new JerLootTables(null)) {
                check(bundled.drops(EntityType.SKELETON.getDefaultLootTable()).stream().anyMatch(d -> d.item.is(Items.BONE)), "Bundled vanilla loot");
                check(bundled.drops(UnderworldVaultLoot.REWARD).size() > 5, "Bundled vault tables");
                if (ModList.get().isLoaded("modern_ite")) {
                    var blaze = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("modern_ite:skeleton_blaze"));
                    check(bundled.drops(blaze.getDefaultLootTable()).stream().anyMatch(d -> d.item.is(Items.BONE)), "Bundled nested Extreme table");
                }
            }
            output(runtime, JEIConfig.VILLAGER_TYPE, item("mite:copper_sword"));
            check(villagers.stream().anyMatch(entry -> entry instanceof JerVillagerTrades.StockPage page
                    && page.getProfession() == VillagerProfession.CLERIC && page.minimumRank == 2
                    && page.getOutputs().stream().anyMatch(stack -> stack.is(Items.ENCHANTED_BOOK))),
                    "Cleric book trades from apprentice onward");
            for (var entry : villagers) if (entry instanceof VillagerEntry villager) {
                check(villager.getOutputs().stream().noneMatch(RemovedDiamondEquipment::isRemoved), "Retired offer " + villager.getName());
                if (villager instanceof JerVillagerTrades.StockPage page) {
                    check(Minecraft.getInstance().font.width(page.getDisplayName()) <= 164, "Trade heading overflows " + page.getDisplayName());
                    if (page.minimumRank < 2) check(page.getOutputs().stream().noneMatch(s -> s.is(Items.ENCHANTED_BOOK)), "Novice book");
                } else check(villager.getVillagerTrades(0).getResults().stream().noneMatch(s -> s.is(Items.ENCHANTED_BOOK)), "Native novice book");
            }
            if (ModList.get().isLoaded("modern_ite")) {
                var blaze = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("modern_ite:skeleton_blaze"));
                var found = output(runtime, JEIConfig.MOB_TYPE, Items.BLAZE_POWDER).stream().filter(m -> m.getEntity().getType() == blaze).toList();
                check(found.size() == 1 && mobs.stream().filter(m -> m.getEntity().getType() == blaze).count() == 1, "Duplicate or missing blaze skeleton");
                check(found.getFirst().getDrops().stream().anyMatch(d -> d.item.is(Items.BONE)), "Missing nested skeleton table");
                output(runtime, JEIConfig.MOB_TYPE, Items.BOLT_ARMOR_TRIM_SMITHING_TEMPLATE);
                check(output(runtime, JEIConfig.MOB_TYPE, Items.SKELETON_SKULL).stream()
                        .anyMatch(m -> m.getEntity().getType() == EntityType.BOGGED), "Bogged beheading");
                output(runtime, JEIConfig.PLANT_TYPE, item("modern_ite:voucher_planting"));
                output(runtime, JEIConfig.DUNGEON_TYPE, item("modern_ite:voucher_fishing"));
                output(runtime, JEIConfig.DUNGEON_TYPE, item("modern_ite:gem_health_6"));
                output(runtime, JEIConfig.MOB_TYPE, item("modern_ite:voucher_villager"));
                output(runtime, JEIConfig.VILLAGER_TYPE, item("mite:mithril_ingot"));
                boolean largeBookPrice = false;
                for (var entry : villagers) if (entry instanceof JerVillagerTrades.StockPage page
                        && page.getProfession() == VillagerProfession.LIBRARIAN) {
                    for (var row : page.getPossibleLevels(null)) for (var trade : page.getVillagerTrades(row)) {
                        var first = trade.getMinCostA();
                        if (!first.is(Items.EMERALD) || !trade.getMinResult().is(Items.ENCHANTED_BOOK)) continue;
                        check(trade.getMinCostB().isEmpty(), "Split emerald price in an ITE book preview");
                        if (first.getCount() > first.getMaxStackSize()) largeBookPrice = true;
                    }
                }
                check(largeBookPrice, "No ITE book above the emerald inventory limit");
                check(output(runtime, JEIConfig.VILLAGER_TYPE, item("mite:emerald_shard")).stream()
                        .anyMatch(e -> e instanceof VillagerEntry v && v.getProfession() == VillagerProfession.SHEPHERD), "Wool payment");
            }
            var emptyFocus = runtime.getJeiHelpers().getFocusFactory().createFocusGroup(List.of());
            for (var entry : mobs) check(manager.createRecipeLayoutDrawable(manager.getRecipeCategory(JEIConfig.MOB_TYPE),
                    entry, emptyFocus).isPresent(), "Invalid mob layout " + entry.getEntity().getType());
            for (var entry : plants) check(manager.createRecipeLayoutDrawable(manager.getRecipeCategory(JEIConfig.PLANT_TYPE),
                    entry, emptyFocus).isPresent(), "Invalid plant layout " + entry.getPlantItemStack());
            for (var entry : villagers) check(manager.createRecipeLayoutDrawable(manager.getRecipeCategory(JEIConfig.VILLAGER_TYPE),
                    entry, emptyFocus).isPresent(), "Invalid trade layout");
            for (var entry : chests) check(manager.createRecipeLayoutDrawable(manager.getRecipeCategory(JEIConfig.DUNGEON_TYPE),
                    entry, emptyFocus).isPresent(), "Invalid chest layout " + entry.getName());
        }

        private static Item item(String id) { return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)); }
        private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    }
}
