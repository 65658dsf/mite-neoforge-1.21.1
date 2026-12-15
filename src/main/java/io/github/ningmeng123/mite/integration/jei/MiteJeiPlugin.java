package io.github.ningmeng123.mite.integration.jei;

import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.item.RemovedDiamondEquipment;
import io.github.ningmeng123.mite.registry.MiteFunctionalBlocks;
import io.github.ningmeng123.mite.rules.R196FurnaceRules;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/** JEI discovers this optional client integration without any common-side linkage. @author NingMeng123 */
@JeiPlugin
public final class MiteJeiPlugin implements IModPlugin {
    private static final Map<String, RecipeType<FurnaceJeiRecipe>> TYPES = recipeTypes();
    private static final Map<String, RecipeType<WorkbenchJeiRecipe>> WORKBENCH_TYPES = workbenchTypes();
    private static final RecipeType<AnvilJeiRecipe> ANVIL_TYPE =
            RecipeType.create(Mite.MOD_ID, "equipment_repair", AnvilJeiRecipe.class);
    private static final RecipeType<SmithingJeiRecipe> SMITHING_TYPE =
            RecipeType.create(Mite.MOD_ID, "material_upgrade", SmithingJeiRecipe.class);
    private static final RecipeType<EnchantingJeiRecipe> ENCHANTING_TYPE =
            RecipeType.create(Mite.MOD_ID, "enchanting", EnchantingJeiRecipe.class);
    private List<FurnaceJeiRecipe> recipes = List.of();
    private AnvilJeiRecipes.Index anvilIndex = new AnvilJeiRecipes.Index(List.of(), java.util.Set.of());
    private WorkbenchJeiRecipes.Index workbenchIndex = new WorkbenchJeiRecipes.Index(List.of(), List.of());
    private SmithingJeiRecipes.Index smithingIndex = new SmithingJeiRecipes.Index(List.of(), List.of());
    private Level recipeLevel;
    private java.util.function.Consumer<IJeiRuntime> jerReplacements;

    private static Map<String, RecipeType<FurnaceJeiRecipe>> recipeTypes() {
        Map<String, RecipeType<FurnaceJeiRecipe>> result = new LinkedHashMap<>();
        R196FurnaceRules.profiles().keySet().forEach(id -> {
            ResourceLocation furnace = ResourceLocation.parse(id);
            result.put(id, RecipeType.create(Mite.MOD_ID,
                    "furnace_" + furnace.getNamespace() + "_" + furnace.getPath(), FurnaceJeiRecipe.class));
        });
        return Collections.unmodifiableMap(result);
    }

    private static Map<String, RecipeType<WorkbenchJeiRecipe>> workbenchTypes() {
        Map<String, RecipeType<WorkbenchJeiRecipe>> result = new LinkedHashMap<>();
        WorkbenchJeiRecipes.categoryProfiles().keySet().forEach(id -> {
            ResourceLocation bench = ResourceLocation.parse(id);
            result.put(id, RecipeType.create(Mite.MOD_ID,
                    "workbench_" + bench.getNamespace() + "_" + bench.getPath(), WorkbenchJeiRecipe.class));
        });
        return Collections.unmodifiableMap(result);
    }

    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(Mite.MOD_ID, "furnaces");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        TYPES.forEach((id, type) -> registration.addRecipeCategories(
                new FurnaceJeiCategory(type, furnace(id), registration.getJeiHelpers().getGuiHelper())));
        WORKBENCH_TYPES.forEach((id, type) -> {
            boolean inventory = id.equals(WorkbenchJeiRecipes.INVENTORY);
            ItemStack bench = inventory ? new ItemStack(Items.CHEST) : furnace(id);
            Component title = inventory ? Component.translatable("jei.mite.inventory_crafting") : bench.getHoverName();
            List<String> catalysts = WorkbenchJeiRecipes.categoryCatalysts(id);
            List<ItemStack> additionalWorkstations = WorkbenchJeiRecipes.categoryWorkstations(id).stream()
                    .filter(workstation -> !catalysts.contains(workstation)).map(MiteJeiPlugin::furnace).toList();
            registration.addRecipeCategories(new WorkbenchJeiCategory(type, bench,
                    registration.getJeiHelpers().getGuiHelper(), title, additionalWorkstations));
        });
        registration.addRecipeCategories(new AnvilJeiCategory(ANVIL_TYPE,
                new ItemStack(Items.ANVIL), registration.getJeiHelpers().getGuiHelper()));
        registration.addRecipeCategories(new SmithingJeiCategory(SMITHING_TYPE, registration.getJeiHelpers().getGuiHelper()));
        registration.addRecipeCategories(new EnchantingJeiCategory(ENCHANTING_TYPE, registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        recipes = List.of();
        workbenchIndex = new WorkbenchJeiRecipes.Index(List.of(), List.of());
        anvilIndex = new AnvilJeiRecipes.Index(List.of(), java.util.Set.of());
        smithingIndex = new SmithingJeiRecipes.Index(List.of(), List.of());
        recipeLevel = null;
        // This is a menu operation rather than a RecipeManager recipe, so JEI cannot discover it automatically.
        registration.addRecipes(ENCHANTING_TYPE, List.of(EnchantingJeiRecipe.goldenApple()));
        jerReplacements = ModList.get().isLoaded("jeresources") ? MiteJerCompat.register(registration) : null;
        Level level = Minecraft.getInstance().level;
        if (level == null) return;
        recipeLevel = level;
        try {
            var built = WorkbenchJeiRecipes.groupedIndex(level);
            WORKBENCH_TYPES.forEach((id, type) -> registration.addRecipes(type,
                    built.recipes().stream().filter(recipe -> recipe.workstationId().equals(id)).toList()));
            workbenchIndex = built;
        } catch (RuntimeException failure) {
            Mite.LOGGER.error("Unable to build MITE workbench recipes for JEI", failure);
        }
        try {
            var repairs = AnvilJeiRecipes.build();
            registration.addRecipes(ANVIL_TYPE, repairs.recipes());
            anvilIndex = repairs;
        } catch (RuntimeException failure) {
            Mite.LOGGER.error("Unable to build MITE anvil repairs for JEI", failure);
        }
        try {
            smithingIndex = SmithingJeiRecipes.index(level);
            registration.addRecipes(SMITHING_TYPE, smithingIndex.recipes());
        } catch (RuntimeException failure) {
            Mite.LOGGER.error("Unable to build MITE timed equipment upgrades for JEI", failure);
        }
        List<FurnaceJeiRecipe> built;
        try {
            built = List.copyOf(FurnaceJeiRecipes.build(level));
        } catch (RuntimeException failure) {
            // Keep JEI's existing views usable if the actual world cannot provide a thermal index.
            Mite.LOGGER.error("Unable to build MITE furnace recipes for JEI", failure);
            return;
        }
        TYPES.forEach((id, type) -> registration.addRecipes(type,
                built.stream().filter(recipe -> recipe.furnaceId().equals(id)).toList()));
        recipes = built;
        recipeLevel = level;
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalysts(RecipeTypes.SMITHING, MiteFunctionalBlocks.SMITHING_TABLES.values().stream()
                .map(table -> new ItemStack(table.get())).toArray(ItemStack[]::new));
        registration.addRecipeCatalysts(ENCHANTING_TYPE, new ItemStack(Items.ENCHANTING_TABLE),
                new ItemStack(MiteFunctionalBlocks.EMERALD_ENCHANTING_TABLE.get()));
        TYPES.forEach((id, type) -> registration.addRecipeCatalysts(type, furnace(id)));
        WORKBENCH_TYPES.forEach((id, type) -> {
            for (String workstation : WorkbenchJeiRecipes.categoryCatalysts(id))
                registration.addRecipeCatalysts(type, furnace(workstation));
        });
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        if (jerReplacements != null) {
            jerReplacements.accept(runtime);
            jerReplacements = null;
        }
        var ingredientManager = runtime.getIngredientManager();
        var removedEquipment = ingredientManager.getAllItemStacks().stream()
                .filter(stack -> RemovedDiamondEquipment.isRemoved(stack) || stack.is(Items.CRAFTER)).toList();
        if (!removedEquipment.isEmpty()) {
            ingredientManager.removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, removedEquipment);
        }
        if (recipeLevel == null || Minecraft.getInstance().level != recipeLevel) return;
        // A catalyst applies to a whole JEI category. The native category cannot express furnace tiers.
        var manager = runtime.getRecipeManager();
        // Preserve JEI's dynamic repair/dye/map/firework extensions and other mods' custom recipe categories.
        if (!workbenchIndex.originals().isEmpty()) manager.hideRecipes(RecipeTypes.CRAFTING, workbenchIndex.originals());
        if (!smithingIndex.originals().isEmpty()) manager.hideRecipes(RecipeTypes.SMITHING, smithingIndex.originals());
        if (workbenchIndex.recipes().stream().anyMatch(recipe -> SuspiciousStewJeiRecipes.isDisplayVariant(recipe.displayId()))) {
            var obsoleteStews = manager.createRecipeLookup(RecipeTypes.CRAFTING).get()
                    .filter(holder -> SuspiciousStewJeiRecipes.isObsoleteVanillaPage(holder, recipeLevel)).toList();
            if (!obsoleteStews.isEmpty()) manager.hideRecipes(RecipeTypes.CRAFTING, obsoleteStews);
        }
        if (workbenchIndex.recipes().stream().anyMatch(recipe -> TippedArrowJeiRecipes.isDisplayVariant(recipe.displayId()))) {
            var obsoleteArrows = manager.createRecipeLookup(RecipeTypes.CRAFTING).get()
                    .filter(holder -> TippedArrowJeiRecipes.isObsoleteVanillaPage(holder, recipeLevel)).toList();
            if (!obsoleteArrows.isEmpty()) manager.hideRecipes(RecipeTypes.CRAFTING, obsoleteArrows);
        }
        if (!anvilIndex.coveredItems().isEmpty()) {
            var obsoleteRepairs = manager.createRecipeLookup(RecipeTypes.ANVIL).get()
                    .filter(recipe -> AnvilJeiRecipes.isCoveredNativeRepair(recipe.getUid(), recipe.getLeftInputs(),
                            recipe.getRightInputs(), anvilIndex.coveredItems())).toList();
            if (!obsoleteRepairs.isEmpty()) manager.hideRecipes(RecipeTypes.ANVIL, obsoleteRepairs);
        }
        if (recipes.isEmpty()) return;
        manager.hideRecipeCategory(RecipeTypes.SMELTING);
        manager.hideRecipeCategory(RecipeTypes.BLASTING);
        manager.hideRecipeCategory(RecipeTypes.SMOKING);
        manager.hideRecipeCategory(RecipeTypes.FUELING);
    }

    @Override
    public void onRuntimeUnavailable() {
        jerReplacements = null;
        recipes = List.of();
        workbenchIndex = new WorkbenchJeiRecipes.Index(List.of(), List.of());
        anvilIndex = new AnvilJeiRecipes.Index(List.of(), java.util.Set.of());
        smithingIndex = new SmithingJeiRecipes.Index(List.of(), List.of());
        recipeLevel = null;
    }

    private static ItemStack furnace(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
    }
}
