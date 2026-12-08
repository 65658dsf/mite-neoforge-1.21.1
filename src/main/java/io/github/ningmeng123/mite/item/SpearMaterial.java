package io.github.ningmeng123.mite.item;

import io.github.ningmeng123.mite.crafting.WorkbenchRules;
import io.github.ningmeng123.mite.registry.MiteMaterials;
import io.github.ningmeng123.mite.rules.EquipmentDurabilityRules.Quality;
import io.github.ningmeng123.mite.rules.EquipmentDurabilityRules.ToolFamily;
import io.github.ningmeng123.mite.rules.EquipmentDurabilityRules.ToolProfile;
import java.util.function.Supplier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** Material progression and kinetic attack windows in ticks. @author NingMeng123 */
public enum SpearMaterial {
    WOOD("wooden", "wood", () -> Items.STICK, Quality.FINE, 0, 15, 13, .70F, 15, 100, 14, 200, 300),
    FLINT("flint", "flint", () -> Items.FLINT, Quality.FINE, 1, 5, 15, .82F, 14, 90, 13, 180, 275),
    COPPER("copper", "copper", () -> Items.COPPER_INGOT, Quality.EXCELLENT, 1, 30, 17, .82F, 13, 80, 12, 165, 250),
    SILVER("silver", "silver", MiteMaterials.SILVER_INGOT, Quality.EXCELLENT, 1, 30, 17, .82F, 13, 80, 12, 165, 250),
    GOLD("golden", "gold", () -> Items.GOLD_INGOT, Quality.SUPERB, 0, 50, 19, .70F, 14, 70, 13, 170, 275),
    IRON("iron", "iron", () -> Items.IRON_INGOT, Quality.MASTERWORK, 2, 30, 19, .95F, 12, 50, 11, 135, 225),
    ANCIENT_METAL("ancient_metal", "ancient_metal", MiteMaterials.ANCIENT_METAL_INGOT, Quality.MASTERWORK, 2, 40, 19, .95F, 12, 50, 11, 135, 225),
    MITHRIL("mithril", "mithril", MiteMaterials.MITHRIL_INGOT, Quality.LEGENDARY, 3, 100, 21, 1.075F, 10, 60, 10, 130, 200),
    ADAMANTIUM("adamantium", "adamantium", MiteMaterials.ADAMANTIUM_INGOT, Quality.LEGENDARY, 4, 40, 23, 1.20F, 8, 50, 9, 110, 175),
    VIBRANIUM("vibranium", "vibranium", MiteMaterials.VIBRANIUM_INGOT, Quality.LEGENDARY, 5, 40, 23, 1.20F, 8, 50, 9, 110, 175);

    public final String path;
    public final String material;
    public final Supplier<Item> repairItem;
    public final ToolProfile profile;
    public final int damage, enchantability, jabTicks, windup, dismountTicks, dismountSpeed, knockbackTicks, damageTicks;
    public final float velocityDamage;

    SpearMaterial(String prefix, String material, Supplier<Item> repairItem, Quality quality, int damage,
            int enchantability, int jabTicks, float velocityDamage, int windup, int dismountTicks,
            int dismountSpeed, int knockbackTicks, int damageTicks) {
        this.path = prefix + "_spear";
        this.material = material;
        this.repairItem = repairItem;
        this.profile = new ToolProfile(ToolFamily.SWORD, WorkbenchRules.materialCapacity(material), quality);
        this.damage = damage;
        this.enchantability = enchantability;
        this.jabTicks = jabTicks;
        this.velocityDamage = velocityDamage;
        this.windup = windup;
        this.dismountTicks = dismountTicks;
        this.dismountSpeed = dismountSpeed;
        this.knockbackTicks = knockbackTicks;
        this.damageTicks = damageTicks;
    }
}
