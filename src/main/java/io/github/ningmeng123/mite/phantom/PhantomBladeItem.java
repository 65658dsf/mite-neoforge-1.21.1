package io.github.ningmeng123.mite.phantom;

import io.github.ningmeng123.mite.enchantment.ConfiguredEnchantments;
import io.github.ningmeng123.mite.enchantment.R196Enchantments;
import io.github.ningmeng123.mite.registry.MitePhantomBlades;
import io.github.ningmeng123.mite.rules.PhantomBladeRules;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantment;

/** A carried core controlling one returning sword, without duplicating inventory items. @author NingMeng123 */
public final class PhantomBladeItem extends Item {
    public static final ResourceKey<Enchantment> SWIFT_STRIKE = R196Enchantments.key("swift_strike");
    private final PhantomBladeRules.Profile base;
    public PhantomBladeItem(String material, Properties properties) {
        super(properties.stacksTo(1));
        this.base = Objects.requireNonNull(PhantomBladeRules.profile(material));
    }
    public String material() { return base.material(); }
    public PhantomBladeRules.Profile baseProfile() { return base; }
    public PhantomBladeRules.Profile profile(ItemStack stack) {
        for (var entry : stack.getTagEnchantments().entrySet()) {
            if (entry.getKey().is(SWIFT_STRIKE))
                return base.withSwiftStrike(ConfiguredEnchantments.effectiveLevel(entry.getKey(), entry.getIntValue()));
        }
        return base;
    }

    private ItemStack sword() { return new ItemStack(MitePhantomBlades.sword(material())); }
    @Override public boolean isEnchantable(ItemStack stack) { return true; }
    @Override public int getEnchantmentValue() {
        // Rusted iron swords have zero enchantability. Even this core must be usable at a table.
        return Math.max(10, sword().getEnchantmentValue());
    }
    public boolean accepts(String id, Predicate<ItemStack> swordRule) {
        return switch (id) {
            case "mite:swift_strike" -> true;
            case "efficiency", "minecraft:efficiency", "unbreaking", "minecraft:unbreaking", "mending", "minecraft:mending" -> false;
            default -> swordRule.test(sword());
        };
    }
    @Override public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment) {
        return enchantment.unwrapKey().map(key -> accepts(key.location().toString(),
                sword -> sword.supportsEnchantment(enchantment))).orElse(false);
    }
    @Override public boolean isPrimaryItemFor(ItemStack stack, Holder<Enchantment> enchantment) {
        return enchantment.unwrapKey().map(key -> accepts(key.location().toString(),
                sword -> sword.isPrimaryItemFor(enchantment))).orElse(false);
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flags) {
        var profile = profile(stack);
        lines.add(Component.translatable("item.mite.phantom_blade.activation").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("item.mite.phantom_blade.stats", number(profile.damage()), number(profile.intervalTicks()/20D))
                .withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.mite.phantom_blade.recharge").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.mite.phantom_blade.swift_strike", PhantomBladeRules.SWIFT_STRIKE_PERCENT)
                .withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.mite.phantom_blade.selection", number(profile.targetRange())).withStyle(ChatFormatting.DARK_GRAY));
    }
    private static String number(double value) { return String.format(Locale.ROOT, "%.2f", value).replaceAll("0+$", "").replaceAll("\\.$", ""); }
}
