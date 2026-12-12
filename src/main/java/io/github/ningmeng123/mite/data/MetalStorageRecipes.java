package io.github.ningmeng123.mite.data;

import io.github.ningmeng123.mite.crafting.BulkMaterialRecipe;
import io.github.ningmeng123.mite.crafting.StackBatchShapelessRecipe;
import io.github.ningmeng123.mite.registry.MiteMetalBlocks;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;

/** Source nine-ingot storage, including the eight-stack inventory exception. @author NingMeng123 */
public final class MetalStorageRecipes extends RecipeProvider {
    private MetalStorageRecipes() { super(null, null); }
    public static void addRecipes(RecipeOutput output) {
        // Copper's modern block identity already exists; its original packing pattern is unchanged.
        for (var entry : MiteMetalBlocks.STORAGE.entrySet()) {
            String material = entry.getKey();
            var ingot = BuiltInRegistries.ITEM.get(ResourceLocation.parse("mite:" + material + "_ingot"));
            var block = entry.getValue().get().asItem();
            ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, block).pattern("III").pattern("III").pattern("III")
                    .define('I', ingot).unlockedBy("has_ingot", has(ingot))
                    .save(output, ResourceLocation.parse("mite:" + material + "_block"));
            output.accept(ResourceLocation.parse("mite:" + material + "_ingots_from_block"),
                    new BulkMaterialRecipe(material + "_ingot", Ingredient.of(block), new ItemStack(ingot, 9)), null);
        }
        MiteMetalBlocks.RAW_STORAGE.forEach((material, block) -> {
            var rawId = ResourceLocation.parse("mite:raw_" + material);
            var raw = BuiltInRegistries.ITEM.get(rawId);
            ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, block.get())
                    .pattern("RRR").pattern("RRR").pattern("RRR").define('R', raw)
                    .unlockedBy("has_raw_metal", has(raw)).save(output, block.getId());
            // As with vanilla raw metals, a complete batch splits into stacks of four, four and one.
            output.accept(rawId, new StackBatchShapelessRecipe(rawId.getPath(), CraftingBookCategory.MISC,
                    new ItemStack(raw, 9), NonNullList.of(Ingredient.EMPTY, Ingredient.of(block.get()))), null);
        });
    }
}
