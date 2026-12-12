package io.github.ningmeng123.mite.registry;

import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.progression.GearModifierRules;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Refined and raw metal storage, including vanilla block identities. @author NingMeng123 */
public final class MiteMetalBlocks {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Mite.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Mite.MOD_ID);
    public static final Map<String, DeferredBlock<Block>> STORAGE = new LinkedHashMap<>();
    public static final Map<String, DeferredBlock<Block>> RAW_STORAGE = new LinkedHashMap<>();
    static {
        for (String material : new String[] {"silver", "ancient_metal", "mithril", "adamantium", "vibranium"}) {
            var block = BLOCKS.registerSimpleBlock(material + "_block", BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK)
                    .strength(io.github.ningmeng123.mite.crafting.WorkbenchRules.materialCapacity(material) * 1.2F)
                    .requiresCorrectToolForDrops());
            STORAGE.put(material, block);
            ITEMS.registerSimpleBlockItem(block, material.equals("vibranium") ? new Item.Properties().stacksTo(4).fireResistant() : new Item.Properties().stacksTo(4));
        }
        for (String material : new String[] {"silver", "mithril", "adamantium"}) {
            var block = BLOCKS.registerSimpleBlock("raw_" + material + "_block",
                    BlockBehaviour.Properties.ofFullCopy(Blocks.RAW_IRON_BLOCK));
            RAW_STORAGE.put(material, block);
            var properties = new Item.Properties().stacksTo(4);
            ITEMS.registerSimpleBlockItem(block, material.equals("adamantium") ? properties.fireResistant() : properties);
        }
    }
    private MiteMetalBlocks() {}
    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        bus.addListener(MiteMetalBlocks::components);
    }
    private static void components(ModifyDefaultComponentsEvent event) {
        event.modify(Items.COPPER_BLOCK, builder -> builder.set(DataComponents.MAX_STACK_SIZE, 4));
    }
    /** Resolve deferred blocks after block registration, before tool components are built. */
    private static final class Materials {
        private static final Map<Block, String> BY_BLOCK = new LinkedHashMap<>();
        static {
            BY_BLOCK.put(Blocks.COPPER_BLOCK, "copper");
            BY_BLOCK.put(Blocks.WAXED_COPPER_BLOCK, "copper");
            BY_BLOCK.put(Blocks.RAW_COPPER_BLOCK, "copper");
            BY_BLOCK.put(Blocks.IRON_BLOCK, "iron");
            BY_BLOCK.put(Blocks.RAW_IRON_BLOCK, "iron");
            BY_BLOCK.put(Blocks.GOLD_BLOCK, "gold");
            BY_BLOCK.put(Blocks.RAW_GOLD_BLOCK, "gold");
            BY_BLOCK.put(Blocks.NETHERITE_BLOCK, "netherite");
            STORAGE.forEach((material, block) -> BY_BLOCK.put(block.get(), material));
            RAW_STORAGE.forEach((material, block) -> BY_BLOCK.put(block.get(), material));
        }
    }
    public static String material(BlockState state) {
        return Materials.BY_BLOCK.get(state.getBlock());
    }
    public static List<Block> aboveHarvestLevel(int level) {
        return Materials.BY_BLOCK.entrySet().stream().filter(entry -> requiredHarvest(entry.getValue()) > level)
                .map(Map.Entry::getKey).toList();
    }
    public static int requiredHarvest(String material) {
        return GearModifierRules.materialHarvestLevel(material);
    }
}
