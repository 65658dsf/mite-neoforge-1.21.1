package io.github.ningmeng123.mite.registry;

import io.github.ningmeng123.mite.Mite;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/** Explicit, reloadable compatibility boundaries for MITE rules. @author NingMeng123 */
public final class MiteTags {
    public static final TagKey<Block> RUNESTONES = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(Mite.MOD_ID, "runestones"));
    public static final TagKey<Block> UNDERWORLD_ORE_REPLACEABLES = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(Mite.MOD_ID, "underworld_ore_replaceables"));
    public static final TagKey<Item> SHEARS =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(Mite.MOD_ID, "shears"));
    public static final TagKey<Block> WOODEN_CLUB_EFFICIENT =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(Mite.MOD_ID, "wooden_club_efficient"));
    public static final TagKey<Block> LOGS_REQUIRING_AXE =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(Mite.MOD_ID, "logs_requiring_axe"));
    public static final TagKey<Item> BELOW_LOG_MINING_TIER =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(Mite.MOD_ID, "below_log_mining_tier"));
    public static final TagKey<Item> SILVER_ORES = commonItemTag("ores/silver");
    public static final TagKey<Item> MITHRIL_ORES = commonItemTag("ores/mithril");
    public static final TagKey<Item> ADAMANTIUM_ORES = commonItemTag("ores/adamantium");
    public static final TagKey<Item> RAW_SILVER = commonItemTag("raw_materials/silver");
    public static final TagKey<Item> RAW_MITHRIL = commonItemTag("raw_materials/mithril");
    public static final TagKey<Item> RAW_ADAMANTIUM = commonItemTag("raw_materials/adamantium");

    private static TagKey<Item> commonItemTag(String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", path));
    }

    private MiteTags() {
    }
}
