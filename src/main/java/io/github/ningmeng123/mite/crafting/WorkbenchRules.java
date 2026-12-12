package io.github.ningmeng123.mite.crafting;

import io.github.ningmeng123.mite.block.MaterialFletchingTableBlock;
import io.github.ningmeng123.mite.block.MaterialSmithingTableBlock;
import io.github.ningmeng123.mite.block.MaterialWorkbenchBlock;
import io.github.ningmeng123.mite.registry.MiteMetalBlocks;
import io.github.ningmeng123.mite.registry.MiteRangedItems;
import io.github.ningmeng123.mite.registry.MiteTools;
import io.github.ningmeng123.mite.registry.MiteUpgradeTemplates;
import io.github.ningmeng123.mite.registry.MiteWorkbenches;
import io.github.ningmeng123.mite.item.EquipmentDurability;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** R196 compares material durability, not ore harvest level. @author NingMeng123 */
public final class WorkbenchRules {
    private WorkbenchRules() {}
    public static float materialCapacity(String material) {
        if (material == null) return 0;
        return switch (material) {
            case "wood" -> .5F;
            case "flint" -> 1F;
            case "obsidian" -> 2F;
            case "rusted_iron", "copper", "silver", "gold" -> 4F;
            case "iron" -> 8F;
            case "ancient_metal", "diamond" -> 16F;
            case "netherite" -> 32F;
            case "mithril" -> 64F;
            case "adamantium" -> 256F;
            case "vibranium" -> 512F;
            default -> 0F;
        };
    }
    public static float capacity(BlockState state) {
        return state.getBlock() instanceof MaterialWorkbenchBlock bench ? materialCapacity(bench.material()) : 0F;
    }

    public static float fletchingCapacity(BlockState state) {
        if (state.is(Blocks.FLETCHING_TABLE)) return materialCapacity("flint");
        return state.getBlock() instanceof MaterialFletchingTableBlock table ? materialCapacity(table.material()) : 0F;
    }

    public static boolean requiresFletchingTable(ItemStack result) {
        return MiteRangedItems.arrowMaterial(result) != null;
    }
    @Nullable
    public static Block requiredWorkbench(ItemStack result) {
        if (result.getItem() instanceof BlockItem item && item.getBlock() instanceof MaterialSmithingTableBlock table) {
            return MiteWorkbenches.TABLES.get(table.material()).get();
        }
        return null;
    }
    public static float required(ItemStack result) {
        if (result.isEmpty()) return 0;
        if (result.getItem() instanceof io.github.ningmeng123.mite.item.SpearItem spear)
            return materialCapacity(spear.material.material);
        var arrow = MiteRangedItems.arrowMaterial(result);
        if (arrow != null) return materialCapacity(arrow.id);
        if (result.is(Items.NETHERITE_INGOT)) return materialCapacity("mithril");
        if (result.getItem() instanceof io.github.ningmeng123.mite.phantom.PhantomBladeItem blade)
            return materialCapacity(blade.material());
        if (result.is(MiteUpgradeTemplates.UPGRADE_TEMPLATE.get())) return materialCapacity("iron");
        float vibranium = VibraniumCrafting.required(result);
        if (vibranium >= 0F) return vibranium;
        var simply = io.github.ningmeng123.mite.compat.simplyswords.SimplySwordsCompat.definition(result);
        if (simply != null) return simply.profile().materialDurability();
        var shield = io.github.ningmeng123.mite.registry.MiteShields.definition(result);
        if (shield != null) return shield.materialDurability();
        if (result.getItem() instanceof io.github.ningmeng123.mite.item.R196ReinforcedBowItem bow)
            return materialCapacity(bow.material());
        if (result.getItem() instanceof io.github.ningmeng123.mite.item.R196CoinItem coin)
            return materialCapacity(coin.material());
        String decorative = io.github.ningmeng123.mite.registry.MiteDecorativeContent.material(result);
        if (decorative != null) return materialCapacity(decorative);
        if (result.getItem() instanceof BlockItem copper && (copper.getBlock() == Blocks.COPPER_TRAPDOOR
                || copper.getBlock() == Blocks.EXPOSED_COPPER_TRAPDOOR || copper.getBlock() == Blocks.WEATHERED_COPPER_TRAPDOOR
                || copper.getBlock() == Blocks.OXIDIZED_COPPER_TRAPDOOR || copper.getBlock() == Blocks.WAXED_COPPER_TRAPDOOR
                || copper.getBlock() == Blocks.WAXED_EXPOSED_COPPER_TRAPDOOR || copper.getBlock() == Blocks.WAXED_WEATHERED_COPPER_TRAPDOOR
                || copper.getBlock() == Blocks.WAXED_OXIDIZED_COPPER_TRAPDOOR)) return materialCapacity("copper");
        var rod = io.github.ningmeng123.mite.registry.MiteRangedItems.rodMaterial(result);
        var carrotRod = io.github.ningmeng123.mite.registry.MiteRangedItems.carrotRodMaterial(result);
        var ranged = rod != null ? rod : carrotRod;
        if (ranged != null) return ranged == io.github.ningmeng123.mite.rules.R196RangedRules.Material.FLINT
                || ranged == io.github.ningmeng123.mite.rules.R196RangedRules.Material.OBSIDIAN ? 0F : materialCapacity(ranged.id);
        if (result.is(Items.FLINT_AND_STEEL)) return materialCapacity("iron");
        if (result.getItem() instanceof io.github.ningmeng123.mite.item.RunestoneItem item)
            return item.getBlock() == io.github.ningmeng123.mite.registry.MiteWorldBlocks.MITHRIL_RUNESTONE.get()
                    ? materialCapacity("mithril") : materialCapacity("adamantium");
        if (result.getItem() instanceof BlockItem item) {
            if (item.getBlock() instanceof MaterialWorkbenchBlock bench) return workshopConstructionCapacity(bench.material());
            if (item.getBlock() instanceof MaterialFletchingTableBlock table)
                return Math.max(materialCapacity("flint"), workshopConstructionCapacity(table.material()));
        }
        var armor = EquipmentDurability.armorProfile(result);
        // Leather is not a metal; retained metal armor follows the same material equipment requirement.
        if (armor != null && armor.materialProtection() > 2) return armor.materialDurability();
        return materialCapacity(MiteTools.requiredBenchMaterial(result));
    }
    /** Check the actual single block so nugget packing and alloy recipes keep their own requirements. */
    @Nullable
    static String unpackingBench(CraftingInput input) {
        if (input.ingredientCount() != 1 || !(input.getItem(0).getItem() instanceof BlockItem item)) return null;
        Block block = item.getBlock();
        if (block == Blocks.COAL_BLOCK) return "flint";
        if (block == Blocks.LAPIS_BLOCK || block == Blocks.REDSTONE_BLOCK) return "copper";
        if (block == Blocks.EMERALD_BLOCK) return "iron";
        if (block == Blocks.DIAMOND_BLOCK) return "ancient_metal";
        if (block == Blocks.NETHERITE_BLOCK) return "mithril";
        return MiteMetalBlocks.material(block.defaultBlockState());
    }

    public static boolean allows(AbstractContainerMenu menu, ItemStack result) {
        if (!correctStation(menu, result)) return false;
        Block bench = requiredWorkbench(result);
        if (bench != null) return menu instanceof CraftingMenu && menu instanceof WorkbenchAccess access
                && access.mite$isWorkbench(bench);
        float required = required(result);
        if (result.getCount() == 9 && (menu instanceof InventoryMenu || menu instanceof CraftingMenu)
                && menu.getSlot(1).container instanceof CraftingContainer grid)
            required = Math.max(required, materialCapacity(unpackingBench(grid.asCraftInput())));
        return required <= 0 || menu instanceof WorkbenchAccess access
                && access.mite$workbenchCapacity() >= required;
    }
    public static boolean allows(AbstractContainerMenu menu, ItemStack result, Level level) {
        if (allows(menu, result)) return true;
        if (requiresFletchingTable(result) || !correctStation(menu, result) || requiredWorkbench(result) != null) return false;
        if (!(menu instanceof CraftingMenu || menu instanceof InventoryMenu)
                || !(menu.getSlot(1).container instanceof CraftingContainer grid)) return false;
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid.asCraftInput(), level);
        return recipe.isPresent()
                && io.github.ningmeng123.mite.api.MiteExtensions.policy().isMaintenanceRecipe(recipe.get().value())
                && ItemStack.matches(result, recipe.get().value().assemble(grid.asCraftInput(), level.registryAccess()));
    }
    private static boolean correctStation(AbstractContainerMenu menu, ItemStack result) {
        return requiresFletchingTable(result) == (menu instanceof FletchingMenu);
    }

    private static float workshopConstructionCapacity(String material) {
        // RecipeHelper excludes obsidian when finding the preceding metal workbench stage.
        return switch (material) {
            case "copper", "silver", "gold" -> 1F;
            case "iron" -> 4F;
            case "ancient_metal" -> 8F;
            case "mithril" -> 16F;
            case "adamantium" -> 64F;
            case "vibranium" -> 256F;
            default -> 0F;
        };
    }
    public static boolean allowsCrafter(Level level, BlockPos pos, ItemStack result) {
        return false;
    }
}
