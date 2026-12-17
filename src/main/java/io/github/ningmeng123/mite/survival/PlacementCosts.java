package io.github.ningmeng123.mite.survival;

import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.mining.MiningProgress;
import io.github.ningmeng123.mite.rules.BlockHardnessRules;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;

/** Placement uses the held block's initial state, independent of mining wear. @author NingMeng123 */
public final class PlacementCosts {
    private PlacementCosts() {}

    // Read membership on every placement so loaded mods and data pack reloads both participate.
    private record Family(TagKey<Item> items, TagKey<Block> blocks, float limit) {
        Family(TagKey<Item> items, float limit) {
            this(items, TagKey.create(Registries.BLOCK, items.location()), limit);
        }

        boolean matches(Holder<Item> item, BlockState state) {
            return item.is(items) || state.is(blocks);
        }
    }

    private static Family extra(String name, float limit) {
        return new Family(TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(
                Mite.MOD_ID, "placement/" + name)), limit);
    }

    // Use narrow material tags. In particular, generic fences and doors can be metal or stone.
    private static final List<Family> FAMILIES = List.of(
            new Family(ItemTags.WOODEN_FENCES, .4F),
            new Family(Tags.Items.FENCES_WOODEN, .4F),
            new Family(ItemTags.WOODEN_SLABS, .4F),
            extra("wooden_slabs", .4F),
            new Family(ItemTags.WOODEN_DOORS, .25F),
            new Family(ItemTags.WOODEN_TRAPDOORS, .8F),
            new Family(ItemTags.SIGNS, .1F),
            new Family(ItemTags.HANGING_SIGNS, BlockTags.ALL_HANGING_SIGNS, .1F),
            new Family(ItemTags.WOODEN_STAIRS, .8F),
            new Family(ItemTags.PLANKS, .8F),
            extra("wooden_boards", .8F),
            new Family(ItemTags.LOGS, 1.2F),
            new Family(ItemTags.BAMBOO_BLOCKS, 1.2F),
            new Family(ItemTags.WOODEN_BUTTONS, .5F),
            new Family(ItemTags.WOODEN_PRESSURE_PLATES, .5F),
            new Family(Tags.Items.FENCE_GATES_WOODEN, 2F),
            new Family(Tags.Items.GLASS_PANES, .1F),
            new Family(Tags.Items.CHESTS_WOODEN, .2F),
            new Family(Tags.Items.BARRELS_WOODEN, .2F),
            new Family(Tags.Items.PLAYER_WORKSTATIONS_CRAFTING_TABLES, 1.6F),
            extra("workbenches", 1.6F),
            new Family(Tags.Items.PLAYER_WORKSTATIONS_FURNACES, 2F),
            extra("furnaces", 2F),
            new Family(Tags.Items.OBSIDIANS, 2.4F),
            new Family(Tags.Items.SANDSTONE_BLOCKS, .8F),
            new Family(Tags.Items.SANDSTONE_STAIRS, .8F),
            new Family(Tags.Items.SANDSTONE_SLABS, .4F),
            new Family(ItemTags.WOOL_CARPETS, .1F),
            new Family(ItemTags.WOOL, .8F),
            new Family(ItemTags.BEDS, .2F),
            new Family(ItemTags.LEAVES, .2F),
            new Family(ItemTags.SAPLINGS, .02F));

    /** R196 uf.tryPlaceHeldItemAsBlock, before the player's Endurance discount. */
    public static float exhaustion(BlockItem item, Level level, BlockPos pos) {
        BlockState state = item.getBlock().defaultBlockState();
        float hardness = MiningProgress.effectiveHardness(state, state.getDestroySpeed(level, pos));
        if (!(hardness > 0F)) return 0F;
        var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        String path = id.getPath();
        // Exact R196 metadata-zero values take precedence. The two original walls already cost 6/8.
        if (id.getNamespace().equals("minecraft") && (BlockHardnessRules.registeredHardness().containsKey(path)
                || BlockHardnessRules.slabHardness().containsKey(path) || path.equals("snow") || path.equals("vine")))
            return Math.min(20F, BlockHardnessRules.placementHardness(id.getNamespace(), path, hardness));

        Holder<Item> held = BuiltInRegistries.ITEM.wrapAsHolder(item);
        for (Family family : FAMILIES) {
            if (family.matches(held, state)) return Math.min(hardness, family.limit());
        }
        if (state.is(BlockTags.WALLS) || held.is(ItemTags.WALLS)) hardness *= 6F / 8F;
        else if (state.is(BlockTags.SLABS) || held.is(ItemTags.SLABS)) hardness *= .5F;
        return Math.min(20F, hardness);
    }
}
