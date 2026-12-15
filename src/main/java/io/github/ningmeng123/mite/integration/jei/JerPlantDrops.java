package io.github.ningmeng123.mite.integration.jei;

import io.github.ningmeng123.mite.api.MiteExtensions;
import io.github.ningmeng123.mite.registry.MiteFoodPlants;
import io.github.ningmeng123.mite.registry.MiteFoods;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import jeresources.api.drop.PlantDrop;
import jeresources.entry.PlantEntry;
import jeresources.jei.JEIConfig;
import jeresources.registry.PlantRegistry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.CropBlock;

/** Normal player harvest, before harvesting enchantments. @author NingMeng123 */
final class JerPlantDrops {
    private JerPlantDrops() {}

    static void register(MiteJerCompat compat) {
        var pages = new ArrayList<PlantEntry>();
        pages.add(plant(Blocks.WHEAT, Items.WHEAT_SEEDS, count(Items.WHEAT, 1, 1), count(Items.WHEAT_SEEDS, 1, 1)));
        pages.add(plant(Blocks.BEETROOTS, Items.BEETROOT_SEEDS, count(Items.BEETROOT, 1, 1), count(Items.BEETROOT_SEEDS, 1, 4)));
        pages.add(plant(Blocks.CARROTS, Items.CARROT, count(Items.CARROT, 2, 3)));
        pages.add(plant(Blocks.POTATOES, Items.POTATO, count(Items.POTATO, 2, 3),
                count(Items.POISONOUS_POTATO, 1, 1, "unripe")));
        Item onion = MiteFoods.get("onion");
        pages.add(plant(MiteFoodPlants.ONIONS.get(), onion, count(onion, 2, 3)));
        Item seeds = MiteFoodPlants.LEMON_SEEDS.get();
        pages.add(plant(MiteFoodPlants.LEMON_CROP.get(), seeds, count(MiteFoods.get("lemon"), 1, 1), count(seeds, 2, 2)));
        Item bush = MiteFoodPlants.BLUEBERRY_BUSH_ITEM.get();
        pages.add(plant(MiteFoodPlants.BLUEBERRY_BUSH.get(), bush, count(MiteFoods.get("blueberries"), 1, 1),
                count(bush, 1, 1, "shears")));
        for (Block grass : List.of(Blocks.SHORT_GRASS, Blocks.TALL_GRASS, Blocks.FERN, Blocks.LARGE_FERN)) {
            boolean fern = grass == Blocks.FERN || grass == Blocks.LARGE_FERN;
            int count = grass == Blocks.TALL_GRASS || grass == Blocks.LARGE_FERN ? 2 : 1;
            pages.add(plant(grass, grass.asItem(), chance(Items.WHEAT_SEEDS, .125F, fern ? null : "scythe"),
                    count(fern ? Items.FERN : Items.SHORT_GRASS, count, count, "shears")));
        }
        pages.add(plant(Blocks.GRASS_BLOCK, Items.GRASS_BLOCK, chance(MiteFoods.get("raw_worm"), 1F / 16, "worm")));
        pages.add(leaves(Blocks.OAK_LEAVES, Items.OAK_SAPLING));
        pages.add(leaves(Blocks.JUNGLE_LEAVES, Items.JUNGLE_SAPLING));
        pages.add(leaves(Blocks.BIRCH_LEAVES, Items.BIRCH_SAPLING));
        pages.add(leaves(Blocks.SPRUCE_LEAVES, Items.SPRUCE_SAPLING));
        var crops = Set.of(Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES, Blocks.BEETROOTS);
        var previous = PlantRegistry.getInstance().getAllPlants().stream()
                .filter(p -> p.getPlant() != null && crops.contains(p.getPlant()) || p.getPlantItemStack().is(Items.TALL_GRASS)).toList();
        compat.replace(JEIConfig.PLANT_TYPE, previous, pages);
    }

    private static PlantEntry leaves(Block leaves, Item sapling) {
        var drops = new ArrayList<PlantDrop>();
        drops.add(chance(sapling, .01F, "leaves"));
        drops.add(chance(Items.STICK, .99F * .05F, "leaves"));
        float fruit = .99F * .95F * .005F;
        if (leaves == Blocks.JUNGLE_LEAVES) drops.add(chance(MiteFoods.get("banana"), fruit, "leaves"));
        if (leaves == Blocks.OAK_LEAVES) {
            drops.add(chance(Items.APPLE, fruit, "apple"));
            drops.add(chance(MiteFoods.get("orange"), fruit, "orange"));
        }
        return plant(leaves, leaves.asItem(), drops.toArray(PlantDrop[]::new));
    }

    private static PlantEntry plant(Block block, Item seed, PlantDrop... drops) {
        var outputs = new ArrayList<>(List.of(drops));
        if (block instanceof CropBlock) MiteExtensions.policy().resourcePreviews().cropDrops(d ->
                outputs.add(chance(d.item(), d.chance(), "mature")));
        var entry = new PlantEntry(new ItemStack(seed), block instanceof BushBlock bush ? bush : null,
                outputs.toArray(PlantDrop[]::new));
        entry.setPlantState(block.defaultBlockState());
        if (!(block instanceof CropBlock)) entry.setSoil((block instanceof BushBlock ? Blocks.GRASS_BLOCK : Blocks.AIR).defaultBlockState());
        return entry;
    }

    private static ItemStack annotated(Item item, String note) {
        var stack = new ItemStack(item);
        if (note != null) stack.set(DataComponents.LORE, new ItemLore(List.of(Component.translatable("mite.jer." + note))));
        return stack;
    }
    private static PlantDrop count(Item item, int min, int max) { return count(item, min, max, null); }
    private static PlantDrop count(Item item, int min, int max, String note) { return new PlantDrop(annotated(item, note), min, max); }
    private static PlantDrop chance(Item item, float chance, String note) { return new PlantDrop(annotated(item, note), chance); }
}
