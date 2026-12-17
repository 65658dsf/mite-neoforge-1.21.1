package io.github.ningmeng123.mite.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import io.github.ningmeng123.mite.enchantment.EnduranceActions;
import io.github.ningmeng123.mite.enchantment.R196EnchantmentCatalog;
import io.github.ningmeng123.mite.mining.MiningProgress;
import io.github.ningmeng123.mite.rules.EquipmentDurabilityRules.ToolFamily;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.CommonHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Charge only after NeoForge has accepted the placement snapshots and cancellation events. @author NingMeng123 */
@Mixin(CommonHooks.class)
public abstract class EnduranceItemUseMixin {
    @WrapOperation(method = "onPlaceItemIntoWorld", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/level/block/state/BlockState;onPlace(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)V"))
    private static void mite$sourceAcceptedItemUse(BlockState state, Level level, BlockPos pos, BlockState before,
            boolean moved, Operation<Void> original, @Local(argsOnly = true) UseOnContext context,
            @Local(ordinal = 1) ItemStack copy, @Share("charged") LocalBooleanRef charged) {
        original.call(state, level, pos, before, moved);
        Player player = context.getPlayer();
        if (player == null || charged.get() || state.equals(before)) return;
        // Charge the original item once. Beds span several snapshots and bamboo initially places a different block.
        if (copy.getItem() instanceof BlockItem item) {
            if (state.isAir()) return;
            EnduranceActions.placing(player, item, pos);
        } else {
            if (!pos.equals(context.getClickedPos())) return;
            ToolFamily family = R196EnchantmentCatalog.family(copy);
            if (family != ToolFamily.HOE && family != ToolFamily.MATTOCK) return;
            EnduranceActions.tilling(player, MiningProgress.effectiveHardness(before, before.getDestroySpeed(level, pos)));
        }
        charged.set(true);
    }
}
