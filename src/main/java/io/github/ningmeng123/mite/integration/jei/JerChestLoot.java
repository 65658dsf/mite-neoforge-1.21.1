package io.github.ningmeng123.mite.integration.jei;

import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.advancement.ReferencedBooks;
import io.github.ningmeng123.mite.api.MiteExtensions;
import io.github.ningmeng123.mite.item.R196RecordItem;
import io.github.ningmeng123.mite.item.RemovedDiamondEquipment;
import io.github.ningmeng123.mite.loot.ArmorStructureLootModifier;
import io.github.ningmeng123.mite.loot.DungeonFoodLoot;
import io.github.ningmeng123.mite.loot.LemonSeedChestLoot;
import io.github.ningmeng123.mite.loot.OverworldTrialLootBalance;
import io.github.ningmeng123.mite.registry.MiteArmorContent;
import io.github.ningmeng123.mite.registry.MiteFoodPlants;
import io.github.ningmeng123.mite.registry.MiteFoods;
import io.github.ningmeng123.mite.worldgen.UnderworldVaultLoot;
import io.github.ningmeng123.mite.worldgen.VillageBlacksmithLoot;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import jeresources.api.drop.LootDrop;
import jeresources.api.util.LootFunctionHelper;
import jeresources.entry.DungeonEntry;
import jeresources.jei.JEIConfig;
import jeresources.platform.Services;
import jeresources.registry.DungeonRegistry;
import jeresources.util.LootTableHelper;
import mezz.jei.api.recipe.IFocus;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootTable;

/** One searchable entry per chest, retaining the source draw denominator even for ineligible rows. @author NingMeng123 */
final class JerChestLoot extends DungeonEntry {
    // Keep distinct potion, arrow and book variants while ignoring stack size.
    private record Reward(Item item, net.minecraft.core.component.DataComponentPatch components) {
        Reward(ItemStack stack) { this(stack.getItem(), stack.getComponentsPatch()); }
    }
    private final Map<Reward, LootDrop> rewards = new LinkedHashMap<>();
    private int min, max;

    private JerChestLoot(String name, int min, int max) {
        super(name, LootTable.EMPTY);
        this.min = min;
        this.max = max;
    }

    static void register(MiteJerCompat compat, JerLootTables tables) {
        var pages = new ArrayList<DungeonEntry>();
        var replaced = new ArrayList<DungeonEntry>();
        var existing = DungeonRegistry.getInstance().getDungeons();
        for (var key : LootTableHelper.getAllChestLootTablesResourceKeys()) {
            var id = key.location();
            var pool = ArmorStructureLootModifier.pools().entrySet().stream()
                    .filter(e -> !e.getKey().equals("dungeon_underworld") && e.getValue().modernTable().equals(id.toString()))
                    .map(Map.Entry::getValue).findFirst().orElse(null);
            try {
                var page = fromTable(tables, key, id.getPath(), pool != null, false);
                if (pool != null) {
                    page.pool(pool, false);
                    page.min += pool.minimumRolls();
                    page.max += pool.maximumRolls();
                }
                page.bonus(key);
                if (page.rewards.isEmpty()) continue;
                pages.add(page);
                existing.stream().filter(e -> e.getName().equals(page.getName())).forEach(replaced::add);
            } catch (RuntimeException ex) {
                Mite.LOGGER.warn("Keeping JER's original chest entry for {}", id, ex);
            }
        }
        var underground = ArmorStructureLootModifier.pools().get("dungeon_underworld");
        var dungeon = new JerChestLoot("mite.jer.underworld_dungeon", underground.minimumRolls(), underground.maximumRolls());
        dungeon.pool(underground, true);
        dungeon.bonus(BuiltInLootTables.SIMPLE_DUNGEON);
        pages.add(dungeon);

        var smith = new JerChestLoot("mite.jer.blacksmith", 3, 8);
        for (var row : VillageBlacksmithLoot.entries())
            smith.put(MiteArmorContent.get(row.item().toString()), row.minimum(), row.maximum(),
                    (float) row.weight() / VillageBlacksmithLoot.totalWeight(), eligibility(row.minimumDay(), row.surfaceOnly()));
        pages.add(smith);

        trial(pages, tables, UnderworldVaultLoot.REWARD, "underworld_vault");
        trial(pages, tables, UnderworldVaultLoot.REWARD_OMINOUS, "underworld_ominous");
        trial(pages, tables, BuiltInLootTables.TRIAL_CHAMBERS_REWARD, "vault");
        trial(pages, tables, BuiltInLootTables.TRIAL_CHAMBERS_REWARD_OMINOUS, "ominous");
        trial(pages, tables, BuiltInLootTables.TRIAL_CHAMBERS_SUPPLY, "supply");
        trial(pages, tables, BuiltInLootTables.TRIAL_CHAMBERS_CORRIDOR, "corridor");
        trial(pages, tables, BuiltInLootTables.TRIAL_CHAMBERS_INTERSECTION, "intersection");
        trial(pages, tables, BuiltInLootTables.TRIAL_CHAMBERS_INTERSECTION_BARREL, "barrel");
        trial(pages, tables, BuiltInLootTables.TRIAL_CHAMBERS_ENTRANCE, "entrance");
        trial(pages, tables, BuiltInLootTables.TRIAL_CHAMBERS_CORRIDOR_DISPENSER, "corridor_dispenser");
        trial(pages, tables, BuiltInLootTables.TRIAL_CHAMBERS_CHAMBER_DISPENSER, "chamber_dispenser");
        trial(pages, tables, BuiltInLootTables.TRIAL_CHAMBERS_WATER_DISPENSER, "water_dispenser");
        trial(pages, tables, BuiltInLootTables.TRIAL_CHAMBERS_CORRIDOR_POT, "pot");

        var fish = new JerChestLoot("mite.jer.fishing", 1, 1);
        fish.put(MiteFoods.get("raw_large_fish"), 1, 1, .2F, Component.translatable("mite.jer.offshore"));
        MiteExtensions.policy().resourcePreviews().fishingDrops(d ->
                fish.put(d.item(), d.min(), d.max(), d.chance(), Component.translatable("mite.jer.fish_roll")));
        pages.add(fish);
        for (var pool : MiteExtensions.policy().resourcePreviews().rewardPools()) {
            var page = new JerChestLoot(pool.name(), 1, 1);
            for (var row : pool.drops()) {
                var note = Component.empty();
                for (String condition : row.conditions()) note.append(Component.translatable(condition));
                page.put(row.item(), row.min(), row.max(), row.chance(), note);
            }
            pages.add(page);
        }
        compat.replace(JEIConfig.DUNGEON_TYPE, replaced, pages);
    }

    private static void trial(List<DungeonEntry> pages, JerLootTables tables, ResourceKey<LootTable> key, String name) {
        try {
            var page = fromTable(tables, key, "mite.jer." + name, false, true);
            if (!page.rewards.isEmpty()) pages.add(page);
        } catch (RuntimeException ex) {
            Mite.LOGGER.warn("Could not read trial chamber rewards from {}", key.location(), ex);
        }
    }

    private static JerChestLoot fromTable(JerLootTables tables, ResourceKey<LootTable> key, String name,
                                          boolean replaceGear, boolean trial) {
        var page = new JerChestLoot(name, 0, 0);
        var helper = Services.PLATFORM.getLootTableHelper();
        for (var pool : helper.getPools(tables.get(key))) {
            if (helper.getLootConditions(pool).isEmpty()) page.min += LootFunctionHelper.getMin(helper.getRolls(pool));
            page.max += LootFunctionHelper.getMax(helper.getRolls(pool)) + LootFunctionHelper.getMax(helper.getBonusRolls(pool));
        }
        for (var drop : tables.drops(key)) {
            if (replaceGear && ArmorStructureLootModifier.replacedGear(drop.item)) continue;
            if (drop.enchanted && drop.item.is(Items.BOOK)) drop.item = new ItemStack(Items.ENCHANTED_BOOK);
            if (trial) {
                if (key.location().getNamespace().equals("minecraft") && OverworldTrialLootBalance.isTarget(drop.item))
                    drop.chance /= OverworldTrialLootBalance.RETENTION_DENOMINATOR;
                page.put(drop.item, drop.minDrop, drop.maxDrop, drop.chance, Component.translatable("mite.jer.pool"));
            } else page.rewards.putIfAbsent(new Reward(drop.item), drop);
        }
        return page;
    }

    private void pool(ArmorStructureLootModifier.Pool pool, boolean underground) {
        for (var row : pool.entries()) {
            Item item = MiteArmorContent.get(row.item());
            var note = item instanceof R196RecordItem ? Component.translatable("mite.jer.unique")
                    : eligibility(row.minimumOverworldDay(), underground && row.item().equals("mite:fishing_rod_ancient_metal_hook"));
            put(item, row.minimum(), row.maximum(), (float) row.weight() / pool.sourceTotalWeight(), note);
        }
    }

    private static Component eligibility(int day, boolean surfaceOnly) {
        var text = Component.translatable("mite.jer.pool");
        if (day > 0) text.append(" ").append(Component.translatable("mite.jer.minimum_day", day));
        if (surfaceOnly) text.append(" Y ≥ 48");
        return text;
    }

    private void bonus(ResourceKey<LootTable> key) {
        float seeds = LemonSeedChestLoot.chance(key.location());
        if (seeds > 0) {
            put(MiteFoodPlants.LEMON_SEEDS.get(), 1, 2, seeds, Component.empty());
            max++;
        }
        if (key.equals(BuiltInLootTables.SIMPLE_DUNGEON)) {
            for (String id : List.of("orange", "onion"))
                put(MiteFoods.get(id), DungeonFoodLoot.MIN_COUNT, DungeonFoodLoot.MAX_COUNT, DungeonFoodLoot.CHANCE, Component.empty());
            max += 2;
        }
        float book = ReferencedBooks.chance(key.location().toString());
        if (book > 0) {
            put(Items.WRITTEN_BOOK, 1, 1, book, Component.translatable("mite.jer.unique"));
            max++;
        }
    }

    private void put(Item item, int low, int high, float probability, Component note) {
        put(new ItemStack(item, Math.max(1, low)), low, high, probability, note);
    }

    private void put(ItemStack stack, int low, int high, float probability, Component note) {
        if (stack.isEmpty() || RemovedDiamondEquipment.isRemoved(stack)) return;
        var drop = new LootDrop(stack, low, high, probability) {
            @Override public Component toStringTextComponent() {
                return super.toStringTextComponent().copy().append(" ").append(note);
            }
            @Override public String formatChance() { return String.format(java.util.Locale.ROOT, "%.2f", chance * 100); }
        };
        rewards.put(new Reward(stack), drop);
    }

    @Override public int getMinStacks() { return min; }
    @Override public int getMaxStacks() { return max; }
    @Override public boolean containsItem(ItemStack stack) { return getChestDrop(stack) != null; }
    @Override public LootDrop getChestDrop(ItemStack stack) {
        var exact = rewards.get(new Reward(stack));
        return exact != null ? exact : rewards.values().stream().filter(d -> d.item.is(stack.getItem())).findFirst().orElse(null);
    }
    @Override public List<ItemStack> getItemStacks(IFocus<ItemStack> focus) {
        // JER's inherited getItems modifies a subList to cycle through more than one screen of items.
        return rewards.values().stream().map(drop -> drop.item)
                .filter(stack -> focus == null || stack.is(focus.getTypedValue().getIngredient().getItem()))
                .collect(Collectors.toCollection(ArrayList::new));
    }
}
