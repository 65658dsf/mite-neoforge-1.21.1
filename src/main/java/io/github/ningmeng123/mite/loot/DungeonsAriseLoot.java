package io.github.ningmeng123.mite.loot;

import io.github.ningmeng123.mite.config.MiteConfig;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Roll occurrence once per item, then reduce its combined quantity across all slots. @author NingMeng123 */
public final class DungeonsAriseLoot {
    private DungeonsAriseLoot() {}

    public static void reduceFixed(Container container, RandomSource random) {
        // Use the freshly loaded stacks directly. setItem would trigger neighbor updates during worldgen.
        var contents = new ArrayList<ItemStack>(container.getContainerSize());
        for (int slot = 0; slot < container.getContainerSize(); slot++) contents.add(container.getItem(slot));
        reduce(contents, random);
    }

    public static void reduce(List<ItemStack> stacks, RandomSource random) {
        int keep = 100 - MiteConfig.dungeonsAriseLootReductionPercent();
        if (keep == 100) return;
        var byItem = new LinkedHashMap<Item, List<ItemStack>>();
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty()) byItem.computeIfAbsent(stack.getItem(), item -> new ArrayList<>()).add(stack);
        }
        for (var group : byItem.values()) {
            if (keep == 0 || random.nextInt(100) >= keep) {
                for (ItemStack stack : group) stack.setCount(0);
                continue;
            }
            int total = 0;
            for (ItemStack stack : group) total += stack.getCount();
            int wanted = total * keep / 100;
            int fraction = total * keep % 100;
            if (fraction > 0 && random.nextInt(100) < fraction) wanted++;
            wanted = Math.max(1, wanted);
            // Sample without replacement so named, enchanted and potion variants keep their own components.
            for (ItemStack stack : group) {
                if (stack.getCount() == total) {
                    stack.setCount(wanted);
                    break;
                }
                int kept = 0;
                for (int i = 0; i < stack.getCount(); i++) {
                    if (wanted > 0 && (wanted == total || random.nextInt(total) < wanted)) {
                        kept++;
                        wanted--;
                    }
                    total--;
                }
                stack.setCount(kept);
            }
        }
    }
}
