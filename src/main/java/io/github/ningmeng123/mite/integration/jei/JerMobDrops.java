package io.github.ningmeng123.mite.integration.jei;

import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.api.MiteExtensions;
import io.github.ningmeng123.mite.api.ResourcePreviews;
import io.github.ningmeng123.mite.entity.MobEquipmentDrops;
import io.github.ningmeng123.mite.entity.MobKind;
import io.github.ningmeng123.mite.entity.R196Cube;
import io.github.ningmeng123.mite.entity.R196Mob;
import io.github.ningmeng123.mite.entity.SourceVanillaMobLoot;
import io.github.ningmeng123.mite.registry.DesertArms;
import io.github.ningmeng123.mite.registry.MiteFoods;
import io.github.ningmeng123.mite.rules.R196MobRules;
import io.github.ningmeng123.mite.rules.R196VanillaMobRules;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import jeresources.api.conditionals.Conditional;
import jeresources.api.drop.LootDrop;
import jeresources.compatibility.CompatBase;
import jeresources.config.Settings;
import jeresources.entry.MobEntry;
import jeresources.jei.JEIConfig;
import jeresources.registry.MobRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import static io.github.ningmeng123.mite.entity.SourceVanillaMobLoot.item;
import static jeresources.api.conditionals.Conditional.*;

/** The source death hooks replace vanilla tables, while Extreme's events append to its own tables. @author NingMeng123 */
final class JerMobDrops {
    private final List<LootDrop> drops = new ArrayList<>();
    private final ResourcePreviews addon = MiteExtensions.policy().resourcePreviews();

    static void register(MiteJerCompat compat, JerLootTables tables) {
        var old = new ArrayList<MobEntry>();
        var pages = new ArrayList<MobEntry>();
        var seen = new java.util.HashSet<EntityType<?>>();
        for (var entry : MobRegistry.getInstance().getMobs()) {
            try {
                if (entry.getEntity() instanceof Mob mob && supported(mob.getType())) {
                    seen.add(mob.getType());
                    new JerMobDrops().append(mob, tables, pages);
                    old.add(entry);
                }
            } catch (RuntimeException ex) {
                Mite.LOGGER.warn("Could not expand a JER mob entry", ex);
            }
        }
        // JER can skip its default registrations when one of the installed loot tables fails to load.
        for (var type : BuiltInRegistries.ENTITY_TYPE) {
            if (seen.contains(type) || !supported(type) || !type.isEnabled(CompatBase.getLevel().enabledFeatures())) continue;
            try {
                if (type.create(CompatBase.getLevel()) instanceof Mob mob) new JerMobDrops().append(mob, tables, pages);
            } catch (RuntimeException ex) {
                Mite.LOGGER.warn("Could not create JER preview for {}", BuiltInRegistries.ENTITY_TYPE.getKey(type), ex);
            }
        }
        compat.replace(JEIConfig.MOB_TYPE, old, pages);
    }

    private static boolean supported(EntityType<?> type) {
        // The addon changes villager rewards and applies beheading to modern undead variants too.
        if (type == EntityType.VILLAGER || type == EntityType.HUSK || type == EntityType.DROWNED
                || type == EntityType.BOGGED || type == EntityType.STRAY)
            return MiteExtensions.policy().resourcePreviews() != ResourcePreviews.NONE;
        if (type.getCategory() == MobCategory.MISC) return false;
        String namespace = BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace();
        return namespace.equals(Mite.MOD_ID) || namespace.equals("modern_ite") || R196VanillaMobRules.managed(type)
                || type == EntityType.PIGLIN_BRUTE || type == EntityType.PILLAGER || type == EntityType.RABBIT;
    }

    private void append(Mob mob, JerLootTables tables, List<MobEntry> pages) {
        var type = mob.getType();
        var source = R196VanillaMobRules.entry(type);
        if (source != null) vanilla(mob);
        else {
            var table = type == DesertArms.SKELETON_HORSE_JOCKEY.get() ? EntityType.SKELETON_HORSE
                    : type == DesertArms.ZOMBIE_HORSE_JOCKEY.get() ? EntityType.ZOMBIE_HORSE : type;
            drops.addAll(tables.drops(table.getDefaultLootTable()));
            if (mob instanceof R196Mob added) species(added.miteKind());
            if (type == DesertArms.PARCHED.get()) equipment(Items.BOW);
            if (type == EntityType.PIGLIN_BRUTE) add(Items.NETHERITE_SCRAP, 0, 1);
            if (type == EntityType.PILLAGER) add(Items.EMERALD, 1, 1);
            if (type == EntityType.RABBIT) {
                drops.removeIf(d -> d.item.is(Items.RABBIT) || d.item.is(Items.COOKED_RABBIT));
                meat(Items.RABBIT, Items.COOKED_RABBIT, 3, false);
            }
        }
        if (SourceVanillaMobLoot.livestock(type)) add(MiteFoods.MANURE.get(), 1, 1, note("manure"));
        if (addon.replacesPlayerDrop(mob, Items.ROTTEN_FLESH)) {
            drops.removeIf(d -> d.item.is(Items.ROTTEN_FLESH));
            add(Items.ROTTEN_FLESH, 1, 1, .25F, notPlayerKill);
        }
        addon.mobDrops(mob, this::extra);
        int size = Math.max(1, Settings.ITEMS_PER_ROW * Settings.ITEMS_PER_COLUMN);
        int xp = mob instanceof R196Mob added ? R196MobRules.entry(added.miteKind()).experience()
                : source != null ? source.experience() : -1;
        // Include a page for species with no fixed loot. JER otherwise silently truncates e.g. lord trims.
        for (int i = 0; i < Math.max(1, drops.size()); i += size) {
            var page = drops.subList(i, Math.min(drops.size(), i + size)).toArray(LootDrop[]::new);
            pages.add(xp < 0 ? MobEntry.create(() -> mob, page) : MobEntry.create(() -> mob, null, xp, page));
        }
    }

    private void extra(ResourcePreviews.Drop reward) {
        if (reward.item() == Items.AIR) return;
        // A charged head and a beheading proc are alternative sources of the same item.
        if (reward.conditions().length == 1 && reward.conditions()[0].equals("mite.jer.beheading")) {
            for (var existing : drops) if (existing.item.is(reward.item())) {
                existing.addConditional(note("also_beheading"));
                return;
            }
        }
        var drop = add(reward.item(), reward.min(), reward.max(), reward.chance());
        if (reward.playerKill()) drop.addConditional(playerKill);
        for (String key : reward.conditions()) drop.addConditional(new Conditional(key));
    }

    private void species(MobKind kind) {
        if (kind == MobKind.REVENANT || kind == MobKind.BONE_LORD || kind == MobKind.ANCIENT_BONE_LORD) {
            String prefix = kind == MobKind.ANCIENT_BONE_LORD ? "ancient_metal_" : "rusted_iron_";
            for (String part : List.of("sword", "battle_axe", "war_hammer", "helmet", "chestplate", "leggings", "boots"))
                equipment(item("mite:" + prefix + part));
        } else if (kind == MobKind.LONGDEAD || kind == MobKind.LONGDEAD_GUARDIAN) {
            for (String part : List.of("sword", "bow", "chainmail_helmet", "chainmail_chestplate", "chainmail_leggings", "chainmail_boots"))
                equipment(item("mite:ancient_metal_" + part));
            if (kind == MobKind.LONGDEAD_GUARDIAN) equipment(item("mite:ancient_metal_dagger"));
        }
        switch (kind) {
            case WIGHT, REVENANT -> zombie(false, kind == MobKind.REVENANT ? 50 : 200);
            case LONGDEAD, LONGDEAD_GUARDIAN, BONE_LORD, ANCIENT_BONE_LORD -> {
                boolean ancient = kind == MobKind.LONGDEAD || kind == MobKind.LONGDEAD_GUARDIAN;
                skeleton(ancient, false);
            }
            case DEMON_SPIDER, BLACK_WIDOW_SPIDER, WOOD_SPIDER, PHASE_SPIDER -> {
                if (kind != MobKind.PHASE_SPIDER) add(Items.STRING, 0, kind == MobKind.DEMON_SPIDER ? 3 : 2, playerKill);
                add(Items.SPIDER_EYE, 1, 1, 1F / 3, playerKill);
            }
            case INFERNAL_CREEPER -> add(Items.GUNPOWDER, 0, 3, affectedByLooting);
            case DIRE_WOLF -> add(Items.LEATHER, 1, 1);
            case JELLY, BLOB, OOZE, PUDDING -> add(R196Cube.sphere(kind), 0, 2, slimeBall, affectedByLooting);
            case EARTH_ELEMENTAL, CLAY_GOLEM -> {
                var materials = kind == MobKind.CLAY_GOLEM ? List.of(Items.CLAY, Items.TERRACOTTA)
                        : List.of(Items.COBBLESTONE, Items.OBSIDIAN, Items.NETHERRACK, Items.END_STONE);
                for (Item material : materials) add(material, 1, 1, note("material"));
            }
            case GHOUL, INVISIBLE_STALKER, HELLHOUND, SHADOW, FIRE_ELEMENTAL, VAMPIRE_BAT, GIANT_VAMPIRE_BAT,
                    NIGHTWING, NETHERSPAWN, COPPERSPINE, HOARY_SILVERFISH -> { }
        }
    }

    private void vanilla(Mob mob) {
        var type = mob.getType();
        if (type == EntityType.ZOMBIE || type == EntityType.ZOMBIE_VILLAGER) {
            boolean villager = type == EntityType.ZOMBIE_VILLAGER;
            zombie(villager, villager ? 50 : 200);
            if (!villager) for (String id : SourceVanillaMobLoot.bonusProduce())
                add(item(id), 1, 1, .1F / SourceVanillaMobLoot.zombieRewards(true).size(), playerKill, affectedByLooting);
            add(Items.ZOMBIE_HEAD, 1, 1, note("charged"));
        } else if (type == EntityType.ZOMBIFIED_PIGLIN) {
            add(Items.ROTTEN_FLESH, 1, 1, .5F, note("flesh"));
            add(Items.GOLD_NUGGET, 0, 1, affectedByLooting);
            add(Items.GOLD_INGOT, 1, 1, .025F, playerKill, affectedByLooting);
        } else if (type == EntityType.SKELETON || type == EntityType.WITHER_SKELETON) {
            skeleton(false, type == EntityType.WITHER_SKELETON);
        } else if (type == EntityType.PIG) meat(Items.PORKCHOP, Items.COOKED_PORKCHOP, 3, true);
        else if (type == EntityType.CHICKEN) {
            add(Items.EGG, 1, 1, note("laid"));
            add(Items.FEATHER, 0, 2, notBurning);
            meat(Items.CHICKEN, Items.COOKED_CHICKEN, 1, true);
        } else if (mob instanceof Sheep sheep) {
            DyeColor color = sheep.getColor();
            add(item("minecraft:" + color.getName() + "_wool"), 1, 1, .5F, notBurning, note("unsheared"));
            add(Items.LEATHER, 1, 1, .5F);
            meat(Items.MUTTON, Items.COOKED_MUTTON, 3, true);
        } else if (type == EntityType.COW || type == EntityType.MOOSHROOM || type == EntityType.HORSE
                || type == EntityType.DONKEY || type == EntityType.MULE) {
            add(Items.LEATHER, 1, 3);
            meat(Items.BEEF, Items.COOKED_BEEF, 3, SourceVanillaMobLoot.livestock(type));
        } else if (type == EntityType.ZOMBIE_HORSE) add(Items.ROTTEN_FLESH, 0, 3);
        else if (type == EntityType.SKELETON_HORSE) add(Items.BONE, 1, 3);
        else if (type == EntityType.SQUID) add(Items.INK_SAC, 1, 1, playerKill);
        else if (type == EntityType.WOLF) add(Items.LEATHER, 1, 1);
        else if (type == EntityType.SPIDER || type == EntityType.CAVE_SPIDER) {
            add(Items.STRING, 0, type == EntityType.SPIDER ? 2 : 3, playerKill);
            add(Items.SPIDER_EYE, 1, 1, 1F / 3, playerKill, note("butchering"));
        } else if (type == EntityType.GHAST) {
            add(Items.GHAST_TEAR, 0, 1);
            add(Items.GUNPOWDER, 0, 2);
        } else if (type == EntityType.ENDERMAN) add(Items.ENDER_PEARL, 0, 1, affectedByLooting);
        else if (type == EntityType.BLAZE) add(Items.BLAZE_ROD, 0, 1, playerKill, affectedByLooting);
        else if (type == EntityType.WITHER) add(Items.NETHER_STAR, 1, 1);
        else if (type == EntityType.SNOW_GOLEM) add(Items.SNOWBALL, 0, 7, affectedByLooting);
        else if (type == EntityType.IRON_GOLEM) {
            add(Items.POPPY, 0, 2);
            add(Items.IRON_NUGGET, 3, 5, playerKill, affectedByLooting);
        } else if (type == EntityType.CREEPER) {
            add(Items.GUNPOWDER, 0, 2, affectedByLooting);
            add(Items.CREEPER_HEAD, 1, 1, note("charged"));
            var discs = SourceVanillaMobLoot.creeperRecords();
            for (Item disc : discs) add(disc, 1, 1, 1F / discs.size(), note("skeleton_kill"));
        } else if (type == EntityType.WITCH) {
            var pool = SourceVanillaMobLoot.witchPool();
            for (String id : pool.stream().distinct().toList()) {
                float chance = (float) Collections.frequency(pool, id) / pool.size();
                if (id.equals("minecraft:potion")) {
                    // MobEntry deduplicates by item, so cycle component variants within each potion slot.
                    for (var variants : List.of(List.of(0, 1), List.of(2, 3, 4, 5))) {
                        var stacks = variants.stream().map(SourceVanillaMobLoot::witchPotion).toList();
                        drops.add(new LootDrop(stacks.getFirst(), 1, 1, chance / 6, note("witch_roll"), affectedByLooting) {
                            @Override public List<ItemStack> getDrops() { return stacks; }
                        });
                    }
                } else add(item(id), 1, 1, chance, note("witch_roll"), affectedByLooting);
            }
        } else if (type == EntityType.SLIME) add(Items.SLIME_BALL, 0, 2, slimeBall, affectedByLooting);
        else if (type == EntityType.MAGMA_CUBE) add(Items.MAGMA_CREAM, 1, 1, .25F, magmaCream, affectedByLooting);
    }

    private void equipment(Item item) {
        if (!MobEquipmentDrops.blocksNaturalDrop(new ItemStack(item))) add(item, 0, 1, equipmentDrop);
    }

    private void zombie(boolean villager, int bound) {
        add(Items.ROTTEN_FLESH, 1, 1, .5F, note("flesh"));
        var rare = SourceVanillaMobLoot.zombieRewards(villager);
        for (Item reward : rare) add(reward, 1, 1, 5F / bound / rare.size(), playerKill, affectedByLooting);
    }

    private void skeleton(boolean ancient, boolean wither) {
        add(Items.BONE, 0, 2);
        if (!wither) add(item(ancient ? "mite:ancient_metal_arrow" : "mite:rusted_iron_arrow"),
                1, 1, ancient ? 1F / 6 : .5F, affectedByLooting, note("archer"));
        var coal = add(Items.COAL, 1, 1, 1F / 3, affectedByLooting);
        var skull = add(Items.WITHER_SKELETON_SKULL, 1, 1, .025F, playerKill, affectedByLooting);
        if (!wither) {
            coal.addConditional(note("wither_variant"));
            skull.addConditional(note("wither_variant"));
        }
    }

    private void meat(Item raw, Item cooked, int max, boolean healthy) {
        var drop = add(raw, 1, max);
        drop.smeltedItem = new ItemStack(cooked);
        if (healthy) drop.addConditional(note("healthy"));
    }

    private static Conditional note(String key) { return new Conditional("mite.jer." + key); }

    private LootDrop add(Item item, int min, int max, Conditional... conditions) {
        return add(item, min, max, 1, conditions);
    }

    private LootDrop add(Item item, int min, int max, float chance, Conditional... conditions) {
        var drop = new LootDrop(item, min, max, chance, conditions) {
            @Override public String formatChance() { return String.format(Locale.ROOT, "%.2f", chance * 100); }
        };
        drops.add(drop);
        return drop;
    }
}
