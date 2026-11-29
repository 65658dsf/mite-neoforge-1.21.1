package io.github.ningmeng123.mite.item;

import io.github.ningmeng123.mite.rules.R196RangedRules.Material;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemLore;

/** Vanilla Arrow stores the exact ammunition stack for bows, crossbows and dispensers. @author NingMeng123 */
public final class R196ArrowItem extends ArrowItem {
    private final Material material;
    public R196ArrowItem(Material material, Properties properties) {
        super(properties.stacksTo(16).component(DataComponents.LORE, damageLore(material.arrowDamage())));
        this.material = material;
    }
    public Material material() { return material; }

    public static ItemLore damageLore(float damage) {
        return new ItemLore(List.of(Component.translatable("item.mite.arrow.damage",
                ItemAttributeModifiers.ATTRIBUTE_MODIFIER_FORMAT.format(damage))
                .withStyle(ChatFormatting.GRAY).withStyle(style -> style.withItalic(false))));
    }
}
