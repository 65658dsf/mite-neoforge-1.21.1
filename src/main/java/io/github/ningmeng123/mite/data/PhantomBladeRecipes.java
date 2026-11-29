package io.github.ningmeng123.mite.data;

import io.github.ningmeng123.mite.phantom.PhantomBladeRecipe;
import io.github.ningmeng123.mite.registry.MiteMetalBlocks;
import io.github.ningmeng123.mite.registry.MitePhantomBlades;
import io.github.ningmeng123.mite.registry.MiteUpgradeTemplates;
import java.util.List;
import java.util.Map;
import net.minecraft.advancements.AdvancementRewards;
import net.minecraft.advancements.critereon.InventoryChangeTrigger;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;

/** Copper uses a workbench ring; the other blades are forged from metal blocks. @author NingMeng123 */
public final class PhantomBladeRecipes {
    private PhantomBladeRecipes() {}

    public static void addRecipes(RecipeOutput output) {
        copper(output);
        smithing(output, "rusted_iron", Items.RAW_IRON_BLOCK, true);
        smithing(output, "gold", Items.GOLD_BLOCK, true);
        smithing(output, "silver", MiteMetalBlocks.STORAGE.get("silver").get().asItem(), true);
        smithing(output, "iron", Items.IRON_BLOCK, true);
        smithing(output, "ancient_metal", MiteMetalBlocks.STORAGE.get("ancient_metal").get().asItem(), false);
        smithing(output, "mithril", MiteMetalBlocks.STORAGE.get("mithril").get().asItem(), true);
        smithing(output, "adamantium", MiteMetalBlocks.STORAGE.get("adamantium").get().asItem(), true);
        smithing(output, "vibranium", MiteMetalBlocks.STORAGE.get("vibranium").get().asItem(), false);
    }

    private static void copper(RecipeOutput output) {
        var recipe = new PhantomBladeRecipe(new ShapedRecipe("mite_phantom_blades", CraftingBookCategory.EQUIPMENT,
                ShapedRecipePattern.of(Map.of('S', Ingredient.of(MitePhantomBlades.sword("copper")), 'C', Ingredient.of(Items.COPPER_BLOCK)),
                        List.of("SSS", "SCS", "SSS")),
                new ItemStack(MitePhantomBlades.get("copper"))));
        var id = ResourceLocation.fromNamespaceAndPath("mite", "copper_phantom_blade");
        var advancement = output.advancement().addCriterion("has_previous_core_or_block", InventoryChangeTrigger.TriggerInstance.hasItems(Items.COPPER_BLOCK))
                .rewards(AdvancementRewards.Builder.recipe(id));
        output.accept(id, recipe, advancement.build(id.withPrefix("recipes/combat/")));
    }

    private static void smithing(RecipeOutput output, String material, Item block, boolean needsSecondBlock) {
        var ingredient = Ingredient.of(block);
        var recipe = new SmithingTransformRecipe(Ingredient.of(MiteUpgradeTemplates.UPGRADE_TEMPLATE.get()), ingredient,
                needsSecondBlock ? ingredient : Ingredient.EMPTY, new ItemStack(MitePhantomBlades.get(material)));
        var id = ResourceLocation.fromNamespaceAndPath("mite", material + "_phantom_blade");
        var advancement = output.advancement().addCriterion("has_metal_block", InventoryChangeTrigger.TriggerInstance.hasItems(block))
                .rewards(AdvancementRewards.Builder.recipe(id));
        output.accept(id, recipe, advancement.build(id.withPrefix("recipes/combat/")));
    }
}
