package io.github.ningmeng123.mite.enchantment;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.ningmeng123.mite.api.MiteExtensions;
import io.github.ningmeng123.mite.config.MiteConfig;
import io.github.ningmeng123.mite.item.RemovedDiamondEquipment;
import io.github.ningmeng123.mite.item.WoodenClubBehavior;
import io.github.ningmeng123.mite.phantom.PhantomBladeItem;
import io.github.ningmeng123.mite.rules.WoodenClubRules;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;

/** Source-budget table selection with native profiles for modern-only enchantments. @author NingMeng123 */
public final class VanillaTableEnchanting {
    public static final String RESOURCE = "/mite/vanilla_table_enchantments.json";
    public static final int MAXIMUM_SELECTION_LEVEL = 30;
    private static final Map<String, Profile> PROFILES = loadProfiles();

    public record Profile(int maximumLevel, int weight, Enchantment.Cost minCost, Enchantment.Cost maxCost,
            List<String> supportedItems, List<String> primaryItems, List<String> exclusiveSet) {
        public Profile {
            if (maximumLevel < 1 || weight < 0 || minCost == null || maxCost == null)
                throw new IllegalArgumentException("Invalid table acquisition profile");
            supportedItems = List.copyOf(supportedItems);
            primaryItems = List.copyOf(primaryItems);
            exclusiveSet = List.copyOf(exclusiveSet);
        }

        public Profile(int maximumLevel, int weight, Enchantment.Cost minCost, Enchantment.Cost maxCost) {
            this(maximumLevel, weight, minCost, maxCost, List.of(), List.of(), List.of());
        }
    }
    private record Candidate(int weight, int cost, int maximum, EnchantmentInstance enchantment) {}

    private VanillaTableEnchanting() {}

    /** Official vanilla metadata is independent of source registry overrides and runtime configuration. */
    public static Map<String, Profile> profiles() { return PROFILES; }

    public static Profile profile(Holder<Enchantment> enchantment) {
        String id = enchantment.unwrapKey().map(key -> key.location().toString()).orElse("");
        Profile vanilla = PROFILES.get(id);
        if (vanilla != null) return vanilla;
        var definition = enchantment.value().definition();
        return new Profile(definition.maxLevel(), definition.weight(), definition.minCost(), definition.maxCost());
    }

    /** The settings/registry cap controls ranks; native power and cost windows still control eligibility. */
    public static int maximumLevel(Holder<Enchantment> enchantment) {
        int registered = enchantment.value().getMaxLevel();
        return enchantment.unwrapKey()
                .map(key -> MiteConfig.enchantmentMaxLevel(key.location().toString(), registered)).orElse(registered);
    }

    /** Material ceilings affect newly selected table results only, never saved components or global configuration. */
    public static int maximumLevel(ItemStack stack, Holder<Enchantment> enchantment) {
        String id = enchantment.unwrapKey().map(key -> key.location().toString()).orElse("");
        var source = R196EnchantmentCatalog.definition(id);
        int materialCap = source == null ? profile(enchantment).maximumLevel()
                : source.sourceTableLevel(R196EnchantmentTable.vibranium(stack));
        return Math.min(materialCap, MiteConfig.enchantmentMaxLevel(id, materialCap));
    }

    /** Vanilla caps effective bookshelf power at fifteen. */
    public static int mappedBookshelves(int accessibleBookshelves) {
        return Math.clamp(accessibleBookshelves, 0, 15);
    }

    /** Native items retain native material bonuses; added materials use their actual enchantability. */
    public static int selectionEnchantability(ItemStack stack) {
        // This retained native ID intentionally represents the source wooden club, not a wooden sword.
        if (stack.is(Items.WOODEN_SWORD)) return WoodenClubRules.ENCHANTABILITY;
        int enchantability = stack.getEnchantmentValue();
        var item = stack.getItem();
        if (BuiltInRegistries.ITEM.getKey(item).getNamespace().equals("minecraft")) {
            // Retained native tools and rods have source overrides for payment; recover their original table bonus.
            if (item instanceof TieredItem tiered) enchantability = tiered.getTier().getEnchantmentValue();
            else if (item instanceof ArmorItem armor) enchantability = armor.getMaterial().value().enchantmentValue();
            else if (item == Items.FISHING_ROD) enchantability = 1;
            else enchantability = item.getEnchantmentValue(stack);
        }
        return Math.max(0, enchantability);
    }

    /** Reproduce native offer RNG independently of the experience-point price. */
    public static int offerStrength(ItemStack stack, int accessibleBookshelves, int slot, long enchantmentSeed) {
        if (slot < 0 || slot > 2) throw new IllegalArgumentException("Invalid enchanting slot");
        RandomSource random = RandomSource.create(enchantmentSeed);
        int strength = 0;
        for (int current = 0; current <= slot; current++)
            strength = EnchantmentHelper.getEnchantmentCost(random, current, mappedBookshelves(accessibleBookshelves), stack);
        return strength < slot + 1 ? 0 : strength;
    }

    /** Official two integer bonuses and triangular fifteen-percent noise, applied once to the whole candidate pool. */
    public static int modifiedPower(ItemStack stack, int selectionLevel, RandomSource random) {
        if (selectionLevel < 1) return 0;
        int enchantability = selectionEnchantability(stack);
        if (enchantability < 1) return 0;
        int power = selectionLevel + 1
                + random.nextInt(enchantability / 4 + 1) + random.nextInt(enchantability / 4 + 1);
        float variation = (random.nextFloat() + random.nextFloat() - 1F) * .15F;
        return Math.max(1, Math.round(power + power * variation));
    }

    public static List<EnchantmentInstance> select(RegistryAccess access, ItemStack stack, int selectionLevel, RandomSource random) {
        return select(access, stack, selectionLevel, random, Integer.MAX_VALUE);
    }

    /** The quoted energy also bounds acquisition power; material bonuses cannot bypass payment. */
    public static List<EnchantmentInstance> select(RegistryAccess access, ItemStack stack, int selectionLevel,
            RandomSource random, int paidEnergy) {
        return access.registryOrThrow(Registries.ENCHANTMENT).getTag(EnchantmentTags.IN_ENCHANTING_TABLE)
                .map(allowed -> select(stack, selectionLevel, random, allowed.stream().toList(), paidEnergy)).orElseGet(List::of);
    }

    /** Source remaining-budget draws; modern-only candidates retain their native primary sets and costs. */
    public static List<EnchantmentInstance> select(ItemStack stack, int selectionLevel, RandomSource random,
            List<Holder<Enchantment>> allowed) {
        return select(stack, selectionLevel, random, allowed, Integer.MAX_VALUE);
    }

    public static List<EnchantmentInstance> select(ItemStack stack, int selectionLevel, RandomSource random,
            List<Holder<Enchantment>> allowed, int paidEnergy) {
        if (stack.isEmpty() || selectionLevel < 1 || paidEnergy < 1 || selectionEnchantability(stack) < 1) return List.of();
        int energy = paidEnergy == Integer.MAX_VALUE ? selectionLevel : paidEnergy;
        int remaining = R196EnchantmentTable.randomizedEnergy(energy, random);
        List<Holder<Enchantment>> participating = new ArrayList<>();
        Set<String> visited = new HashSet<>();
        for (Holder<Enchantment> holder : allowed) {
            String id = holder.unwrapKey().map(key -> key.location().toString()).orElse(null);
            if (id == null || !visited.add(id)) continue;
            if (!primaryItem(stack, holder) || !ConfiguredEnchantments.availableForRandomSelection(holder, random)) continue;
            participating.add(holder);
        }
        List<Candidate> selected = new ArrayList<>();
        while (remaining > 0 && selected.size() < 3) {
            List<Candidate> candidates = new ArrayList<>();
            for (Holder<Enchantment> holder : participating) {
                if (selected.stream().anyMatch(previous -> !tableCompatible(stack, previous.enchantment().enchantment, holder))) continue;
                var source = R196EnchantmentCatalog.definition(holder.unwrapKey().orElseThrow().location().toString());
                var profile = profile(holder);
                int weight = source == null ? profile.weight() : source.weight();
                if (weight <= 0) continue;
                int maximum = maximumLevel(stack, holder);
                for (int level = maximum; level >= holder.value().getMinLevel(); level--) {
                    int cost = source == null ? profile.minCost().calculate(level) : source.sourceMinCost(level);
                    if (cost > remaining) continue;
                    candidates.add(new Candidate(weight, cost, maximum, new EnchantmentInstance(holder, level)));
                    break;
                }
            }
            if (candidates.isEmpty()) break;
            Candidate chosen = weighted(candidates, random);
            if (selected.size() < 2 && candidates.size() > 1 && chosen.maximum() > 1 && random.nextInt(2) == 0) {
                int level = random.nextInt(chosen.enchantment().level) + 1;
                var source = R196EnchantmentCatalog.definition(chosen.enchantment().enchantment.unwrapKey().orElseThrow().location().toString());
                int cost = source == null ? profile(chosen.enchantment().enchantment).minCost().calculate(level) : source.sourceMinCost(level);
                chosen = new Candidate(chosen.weight(), cost, chosen.maximum(), new EnchantmentInstance(chosen.enchantment().enchantment, level));
            }
            selected.add(chosen);
            remaining -= chosen.cost() + 5;
            if (remaining < 5) break;
        }
        List<EnchantmentInstance> shuffled = new ArrayList<>();
        while (!selected.isEmpty()) shuffled.add(selected.remove(random.nextInt(selected.size())).enchantment());
        return shuffled;
    }

    private static boolean tableCompatible(ItemStack stack, Holder<Enchantment> left, Holder<Enchantment> right) {
        boolean original = compatible(left, right) && R196EnchantmentCatalog.compatible(
                left.unwrapKey().orElseThrow().location().toString(), right.unwrapKey().orElseThrow().location().toString());
        return MiteExtensions.policy().tableEnchantmentsCompatible(stack, left, right, original);
    }

    /** Source registry overrides must not remove a native item's ordinary table enchantments. */
    public static boolean primaryItem(ItemStack stack, Holder<Enchantment> enchantment) {
        return stack.is(Items.BOOK) || matchesEquipment(stack, enchantment, true);
    }

    /** Books use the same equipment categories, including secondary targets such as axes and helmets. */
    static boolean supportsBook(ItemStack stack, Holder<Enchantment> enchantment) {
        return matchesEquipment(stack, enchantment, false);
    }

    private static boolean matchesEquipment(ItemStack stack, Holder<Enchantment> enchantment, boolean primary) {
        if (stack.isEmpty() || RemovedDiamondEquipment.isRemoved(stack)) return false;
        String id = enchantment.unwrapKey().map(key -> key.location().toString()).orElse("");
        if (stack.getItem() instanceof PhantomBladeItem blade)
            return blade.accepts(id, sword -> matchesEquipment(sword, enchantment, primary));
        // Apply add-on restrictions after combining the native category, source rule and item hook.
        return MiteExtensions.policy().enchantmentApplicable(id, stack, defaultTarget(stack, enchantment, id, primary));
    }

    private static boolean defaultTarget(ItemStack stack, Holder<Enchantment> enchantment, String id, boolean primary) {
        // The retained wooden_sword ID represents a club. Its source books include Stun.
        if (stack.is(Items.WOODEN_SWORD)) return WoodenClubBehavior.allowsEnchantment(enchantment)
                || !primary && R196EnchantmentCatalog.nativeSupported(id, stack);
        Profile vanilla = PROFILES.get(id);
        if (vanilla != null) {
            if (matchesProfile(stack, vanilla, primary)) return true;
            if (!BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals("minecraft")) {
                ItemStack equivalent = nativeEquipmentCategory(stack);
                if (!equivalent.isEmpty() && matchesProfile(equivalent, vanilla, primary)) return true;
            }
            if (primary) return false;
        }
        if (R196EnchantmentCatalog.nativeSupported(id, stack)) return true;
        // The stack's supportsEnchantment hook enters this method, so delegate to the item directly.
        return primary ? stack.isPrimaryItemFor(enchantment) : stack.getItem().supportsEnchantment(stack, enchantment);
    }

    private static boolean matchesProfile(ItemStack stack, Profile profile, boolean primary) {
        return matchesItemSet(stack, profile.supportedItems()) && (!primary || matchesItemSet(stack, profile.primaryItems()));
    }

    /** Added materials inherit their native equipment category, including native primary-item restrictions. */
    private static ItemStack nativeEquipmentCategory(ItemStack stack) {
        var item = stack.getItem();
        if (item instanceof ArmorItem armor) return switch (armor.getType()) {
            case HELMET -> new ItemStack(Items.IRON_HELMET);
            case CHESTPLATE -> new ItemStack(Items.IRON_CHESTPLATE);
            case LEGGINGS -> new ItemStack(Items.IRON_LEGGINGS);
            case BOOTS -> new ItemStack(Items.IRON_BOOTS);
            default -> ItemStack.EMPTY;
        };
        if (item instanceof BowItem) return new ItemStack(Items.BOW);
        if (item instanceof FishingRodItem) return new ItemStack(Items.FISHING_ROD);
        if (item instanceof ShieldItem) return new ItemStack(Items.SHIELD);
        var family = R196EnchantmentCatalog.family(stack);
        if (family == null) return ItemStack.EMPTY;
        return new ItemStack(switch (family) {
            case SWORD, DAGGER, KNIFE, CLUB, CUDGEL, WAR_HAMMER -> Items.IRON_SWORD;
            case AXE, HATCHET, BATTLE_AXE -> Items.IRON_AXE;
            case PICKAXE, MATTOCK -> Items.IRON_PICKAXE;
            case SHOVEL -> Items.IRON_SHOVEL;
            case HOE, SCYTHE -> Items.IRON_HOE;
            case SHEARS -> Items.SHEARS;
        });
    }

    private static boolean matchesItemSet(ItemStack stack, List<String> entries) {
        for (String entry : entries) {
            if (entry.startsWith("#")) {
                if (stack.is(TagKey.create(Registries.ITEM, ResourceLocation.parse(entry.substring(1))))) return true;
            } else if (BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(ResourceLocation.parse(entry))) return true;
        }
        return false;
    }

    /** Check both native exclusive sets; custom enchantments retain their data-driven exclusions. */
    public static boolean compatible(Holder<Enchantment> first, Holder<Enchantment> second) {
        return !first.equals(second) && !excludes(first, second) && !excludes(second, first);
    }

    private static boolean excludes(Holder<Enchantment> owner, Holder<Enchantment> other) {
        Profile vanilla = owner.unwrapKey().map(key -> PROFILES.get(key.location().toString())).orElse(null);
        if (vanilla == null) return owner.value().exclusiveSet().contains(other);
        for (String entry : vanilla.exclusiveSet()) {
            if (entry.startsWith("#")) {
                if (other.is(TagKey.create(Registries.ENCHANTMENT, ResourceLocation.parse(entry.substring(1))))) return true;
            } else if (other.unwrapKey().map(key -> key.location().equals(ResourceLocation.parse(entry))).orElse(false)) return true;
        }
        return false;
    }

    private static Candidate weighted(List<Candidate> candidates, RandomSource random) {
        int weight = 0;
        for (Candidate candidate : candidates) weight = Math.addExact(weight, candidate.weight());
        int roll = random.nextInt(weight);
        for (Candidate candidate : candidates) {
            roll -= candidate.weight();
            if (roll < 0) return candidate;
        }
        throw new IllegalStateException("Missing table weighted candidate");
    }

    private static Map<String, Profile> loadProfiles() {
        try (var stream = VanillaTableEnchanting.class.getResourceAsStream(RESOURCE)) {
            if (stream == null) throw new IllegalStateException("Missing vanilla table acquisition profiles: " + RESOURCE);
            var root = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            if (root.get("schema").getAsInt() != 2) throw new IllegalStateException("Unsupported vanilla table profile schema");
            Map<String, Profile> profiles = new HashMap<>();
            for (var element : root.getAsJsonArray("enchantments")) {
                JsonObject entry = element.getAsJsonObject();
                String id = entry.get("id").getAsString();
                if (!id.startsWith("minecraft:") || profiles.put(id, new Profile(entry.get("max_level").getAsInt(),
                        entry.get("weight").getAsInt(), cost(entry.getAsJsonObject("min_cost")),
                        cost(entry.getAsJsonObject("max_cost")), strings(entry.getAsJsonArray("supported_items")),
                        strings(entry.getAsJsonArray("primary_items")), strings(entry.getAsJsonArray("exclusive_set")))) != null)
                    throw new IllegalStateException("Invalid or duplicate vanilla table profile " + id);
            }
            return Map.copyOf(profiles);
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot load vanilla table acquisition profiles", exception);
        }
    }

    private static Enchantment.Cost cost(JsonObject value) {
        return new Enchantment.Cost(value.get("base").getAsInt(), value.get("per_level_above_first").getAsInt());
    }

    private static List<String> strings(JsonArray values) {
        List<String> entries = new ArrayList<>();
        for (var value : values) entries.add(value.getAsString());
        return List.copyOf(entries);
    }
}
