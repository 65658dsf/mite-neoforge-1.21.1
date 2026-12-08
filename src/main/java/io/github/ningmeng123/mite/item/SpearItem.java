package io.github.ningmeng123.mite.item;

import io.github.ningmeng123.mite.combat.SpearCombat;
import io.github.ningmeng123.mite.registry.DesertArms;
import io.github.ningmeng123.mite.rules.EquipmentDurabilityRules;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.ItemTags;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** A melee spear with a sustained kinetic attack. @author NingMeng123 */
public final class SpearItem extends Item implements EquipmentDurability.Profiled {
    public final SpearMaterial material;

    public SpearItem(SpearMaterial material, Properties properties) {
        super(properties(material, properties));
        this.material = material;
    }

    private static Properties properties(SpearMaterial material, Properties properties) {
        if (material == SpearMaterial.VIBRANIUM || material == SpearMaterial.ADAMANTIUM) properties.fireResistant();
        return properties.durability(EquipmentDurabilityRules.baseToolDurability(material.profile))
                .attributes(ItemAttributeModifiers.builder()
                        .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, material.damage,
                                AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                        .add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, 20D / material.jabTicks - 4D,
                                AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND).build());
    }

    @Override public EquipmentDurabilityRules.ToolProfile durabilityProfile() { return material.profile; }
    @Override public int getEnchantmentValue() { return material.enchantability; }
    @Override public boolean isValidRepairItem(ItemStack stack, ItemStack ingredient) {
        if (material == SpearMaterial.WOOD) return ingredient.is(ItemTags.PLANKS);
        return ingredient.is(material.repairItem.get()) || super.isValidRepairItem(stack, ingredient);
    }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flags) {
        tooltip.add(Component.translatable("tooltip.mite.spear.controls").withStyle(ChatFormatting.GRAY));
    }
    @Override public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) { return false; }
    @Override public int getUseDuration(ItemStack stack, LivingEntity owner) { return 72000; }
    @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.SPEAR; }
    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(player.getItemInHand(hand));
        if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(player.getItemInHand(hand));
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override public void onStopUsing(ItemStack stack, LivingEntity owner, int remaining) {
        if (owner instanceof Player player) {
            // 1.21.1 keys use cooldowns by item. Switching spears must still respect charge recovery.
            for (var other : SpearMaterial.values()) player.getCooldowns().addCooldown(DesertArms.spear(other), material.jabTicks);
        }
    }

    @Override public void onUseTick(Level level, LivingEntity owner, ItemStack stack, int remaining) {
        if (!level.isClientSide && owner.getUsedItemHand() == InteractionHand.MAIN_HAND)
            SpearCombat.charge(owner, stack, material, getUseDuration(stack, owner) - remaining);
    }

    @Override public boolean onLeftClickEntity(ItemStack stack, Player player, Entity target) {
        if (player instanceof ServerPlayer serverPlayer) SpearCombat.jab(serverPlayer);
        return true;
    }
}
