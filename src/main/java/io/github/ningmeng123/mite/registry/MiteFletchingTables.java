package io.github.ningmeng123.mite.registry;

import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.block.MaterialFletchingTableBlock;
import io.github.ningmeng123.mite.crafting.FletchingMenu;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Material variants share the capacity scale of the corresponding workbenches. @author NingMeng123 */
public final class MiteFletchingTables {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Mite.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Mite.MOD_ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Mite.MOD_ID);
    public static final DeferredHolder<MenuType<?>, MenuType<FletchingMenu>> MENU = MENUS.register("fletching",
            () -> new MenuType<>(FletchingMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static final Map<String, DeferredBlock<MaterialFletchingTableBlock>> TABLES = new LinkedHashMap<>();

    static {
        for (String material : MiteWorkbenches.TABLES.keySet()) {
            if (material.equals("flint")) continue;
            var block = BLOCKS.registerBlock(material + "_fletching_table",
                    properties -> new MaterialFletchingTableBlock(material, properties),
                    BlockBehaviour.Properties.ofFullCopy(Blocks.FLETCHING_TABLE));
            TABLES.put(material, block);
            var properties = new Item.Properties().stacksTo(4);
            if (material.equals("vibranium")) properties.fireResistant();
            ITEMS.registerSimpleBlockItem(block, properties);
        }
    }

    private MiteFletchingTables() {}

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        MENUS.register(bus);
    }
}
