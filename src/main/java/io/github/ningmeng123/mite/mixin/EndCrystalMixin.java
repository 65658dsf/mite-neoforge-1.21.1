package io.github.ningmeng123.mite.mixin;

import io.github.ningmeng123.mite.progression.GearModifierRules;
import io.github.ningmeng123.mite.registry.MiteTools;
import io.github.ningmeng123.mite.rules.EquipmentDurabilityRules.ToolFamily;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Only a direct strike with an adamantium-tier or stronger pickaxe can break a crystal. @author NingMeng123 */
@Mixin(EndCrystal.class)
public abstract class EndCrystalMixin {
    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void mite$requirePickaxe(DamageSource source, float damage, CallbackInfoReturnable<Boolean> result) {
        if (source.is(DamageTypes.PLAYER_ATTACK) && source.getDirectEntity() instanceof Player player
                && source.getEntity() == player) {
            var tool = MiteTools.definition(player.getMainHandItem());
            if (tool != null && tool.family() == ToolFamily.PICKAXE
                    && tool.harvestLevel() >= GearModifierRules.materialHarvestLevel("adamantium")) return;
        }
        result.setReturnValue(false);
    }
}
