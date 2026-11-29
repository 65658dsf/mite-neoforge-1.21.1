package io.github.ningmeng123.mite.integration.jei;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.item.crafting.TippedArrowRecipe;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;

/** Potion-specific fletching pages for the native dynamic tipped-arrow recipe. @author NingMeng123 */
final class TippedArrowJeiRecipes {
    private static final String DISPLAY_PREFIX = "jei_tipped_arrow/";

    private TippedArrowJeiRecipes() {}

    static List<RecipeHolder<CraftingRecipe>> variants(RecipeHolder<CraftingRecipe> source, Level level) {
        if (!(source.value() instanceof TippedArrowRecipe recipe)) return List.of();
        ItemStack arrow = new ItemStack(Items.ARROW);
        Ingredient arrows = Ingredient.of(Items.ARROW);
        return level.registryAccess().registryOrThrow(Registries.POTION).holders()
                .<RecipeHolder<CraftingRecipe>>map(potion -> {
                    ItemStack lingering = PotionContents.createItemStack(Items.LINGERING_POTION, potion);
                    List<ItemStack> grid = new ArrayList<>(Collections.nCopies(9, arrow));
                    grid.set(4, lingering);
                    ItemStack result = recipe.assemble(CraftingInput.of(3, 3, grid), level.registryAccess());
                    var pattern = ShapedRecipePattern.of(Map.of('A', arrows,
                            'P', DataComponentIngredient.of(false, lingering)), List.of("AAA", "APA", "AAA"));
                    var potionId = potion.key().location();
                    var id = ResourceLocation.fromNamespaceAndPath("mite", DISPLAY_PREFIX
                            + source.id().getNamespace() + "/" + source.id().getPath() + "/"
                            + potionId.getNamespace() + "/" + potionId.getPath());
                    return new RecipeHolder<>(id, new ShapedRecipe("", recipe.category(), pattern, result));
                }).toList();
    }

    static boolean isDisplayVariant(ResourceLocation id) {
        return id.getNamespace().equals("mite") && id.getPath().startsWith(DISPLAY_PREFIX);
    }

    static boolean isObsoleteVanillaPage(RecipeHolder<CraftingRecipe> holder, Level level) {
        return holder.id().getNamespace().equals("minecraft") && holder.id().getPath().startsWith("jei.tipped.arrow.")
                && holder.value().getResultItem(level.registryAccess()).is(Items.TIPPED_ARROW);
    }
}
